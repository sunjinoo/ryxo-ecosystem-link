package com.dsx.hwmon;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One Windows performance counter, read the way the operating system's own tools read it.
 *
 * <p>PDH (the Performance Data Helper) is the documented, supported way to read the counters Task Manager shows.
 * A rate counter answers from the difference between two collections, so this class collects once when it is
 * created and then answers with the interval since the previous collect: a provider calls {@link #collect()} once
 * per sample and gets the rate over that sample, with no extra polling and no sleeping.
 *
 * <p>Everything is guarded. A counter path this machine does not publish, a query that fails to open, or a value the
 * system marks invalid all come back as an empty map plus a reason, never as a zero.
 */
public final class PdhQuery implements AutoCloseable {

    private interface Pdh extends Library {
        int PdhOpenQueryW(String dataSource, Pointer userData, PointerByReference query);
        int PdhAddEnglishCounterW(Pointer query, String path, Pointer userData, PointerByReference counter);
        int PdhCollectQueryData(Pointer query);
        int PdhGetFormattedCounterArrayW(Pointer counter, int format, IntByReference bufferSize,
                                         IntByReference itemCount, Pointer buffer);
        int PdhCloseQuery(Pointer query);
        int PdhRemoveCounter(Pointer counter);
    }

    /** PDH_FMT_DOUBLE. */
    private static final int FMT_DOUBLE = 0x00000200;
    /** PDH_MORE_DATA: the buffer was too small and the required size is in bufferSize. */
    private static final int PDH_MORE_DATA = 0x800007D2;
    /** PDH_CSTATUS_VALID_DATA / PDH_CSTATUS_NEW_DATA: the value may be used. */
    private static final int CSTATUS_VALID = 0x00000000;
    private static final int CSTATUS_NEW = 0x00000001;

    private static Pdh pdh;
    private static boolean loadTried;
    private static String loadProblem = "";

    private final String path;
    private Pointer query;
    private Pointer counter;
    private String problem = "";
    private boolean primed;

    public PdhQuery(String path) {
        this.path = path;
    }

    private static synchronized boolean load() {
        if (loadTried) return pdh != null;
        loadTried = true;
        if (!PlatformInfo.WINDOWS) {
            loadProblem = "the performance counters are not present on this system";
            return false;
        }
        try {
            pdh = Native.load("pdh", Pdh.class);
        } catch (Throwable t) {
            loadProblem = "the Windows performance counter library (pdh.dll) could not be loaded: " + t.getMessage();
            pdh = null;
        }
        return pdh != null;
    }

    public static String loadProblem() { return loadProblem; }

    /** Opens the query and adds the counter. Returns empty on success, or the reason it could not. */
    public synchronized String open() {
        if (query != null) return "";
        if (!load()) return loadProblem;
        try {
            PointerByReference q = new PointerByReference();
            int rc = pdh.PdhOpenQueryW(null, null, q);
            if (rc != 0) {
                problem = "PdhOpenQuery failed with code 0x" + Integer.toHexString(rc);
                return problem;
            }
            PointerByReference c = new PointerByReference();
            int rc2 = pdh.PdhAddEnglishCounterW(q.getValue(), path, null, c);
            if (rc2 != 0) {
                pdh.PdhCloseQuery(q.getValue());
                problem = "this machine does not publish the counter " + path + " (code 0x" + Integer.toHexString(rc2) + ")";
                return problem;
            }
            query = q.getValue();
            counter = c.getValue();
            // the first collect primes the rate counters; without it the first read has no interval to divide by
            pdh.PdhCollectQueryData(query);
            primed = true;
            problem = "";
            return "";
        } catch (Throwable t) {
            problem = "the performance counter could not be opened: " + t.getMessage();
            Log.warn("pdh " + path + ": " + problem);
            query = null;
            counter = null;
            return problem;
        }
    }

    public synchronized String problem() { return problem; }

    public boolean isOpen() { return query != null; }

    /**
     * Collects once and returns instance name to value for every instance of the counter. Empty when the counter
     * answered nothing, which is a real answer on a machine with no such instance.
     */
    public synchronized Map<String, Double> collect() {
        Map<String, Double> out = new LinkedHashMap<>();
        if (query == null && !open().isEmpty()) return out;
        if (!primed) {
            pdh.PdhCollectQueryData(query);
            primed = true;
        }
        try {
            int rc = pdh.PdhCollectQueryData(query);
            if (rc != 0) {
                problem = "PdhCollectQueryData failed with code 0x" + Integer.toHexString(rc);
                return out;
            }
            IntByReference size = new IntByReference(0);
            IntByReference count = new IntByReference(0);
            int rc2 = pdh.PdhGetFormattedCounterArrayW(counter, FMT_DOUBLE, size, count, null);
            if ((rc2 & 0xFFFFFFFFL) != (PDH_MORE_DATA & 0xFFFFFFFFL) && rc2 != 0) {
                problem = "PdhGetFormattedCounterArray failed with code 0x" + Integer.toHexString(rc2);
                return out;
            }
            if (size.getValue() <= 0 || count.getValue() <= 0) return out;
            Pointer buf = new com.sun.jna.Memory(size.getValue());
            int rc3 = pdh.PdhGetFormattedCounterArrayW(counter, FMT_DOUBLE, size, count, buf);
            if (rc3 != 0) {
                problem = "PdhGetFormattedCounterArray failed with code 0x" + Integer.toHexString(rc3);
                return out;
            }
            // PDH_FMT_COUNTERVALUE_ITEM_W: a pointer to the instance name, then the status, then the value
            int itemSize = Native.POINTER_SIZE + 8 + 8;
            for (int i = 0; i < count.getValue(); i++) {
                Pointer item = buf.share((long) i * itemSize);
                Pointer namePtr = item.getPointer(0);
                int status = item.getInt(Native.POINTER_SIZE);
                double value = item.getDouble(Native.POINTER_SIZE + 8);
                if (status != CSTATUS_VALID && status != CSTATUS_NEW) continue;
                if (namePtr == null) continue;
                String name = namePtr.getWideString(0);
                out.put(name, value);
            }
            problem = "";
        } catch (Throwable t) {
            problem = "the performance counter could not be read: " + t.getMessage();
            Log.warn("pdh " + path + ": " + problem);
        }
        return out;
    }

    @Override
    public synchronized void close() {
        try {
            if (counter != null && pdh != null) pdh.PdhRemoveCounter(counter);
            if (query != null && pdh != null) pdh.PdhCloseQuery(query);
        } catch (Throwable ignored) {
            // closing a query the system already dropped is not an error worth reporting
        }
        counter = null;
        query = null;
    }
}
