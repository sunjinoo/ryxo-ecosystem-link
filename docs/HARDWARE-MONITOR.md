# RYXO hardware monitoring and gaming performance

An independent module of RYXO Desktop. It does not use MSI Afterburner, its processes, its shared memory or any of
its interfaces, and it does not need it installed. Every figure comes from a documented operating-system or vendor
interface, and every figure names the interface it came from.

## Sources

| Source | What it answers | Platform |
|---|---|---|
| OSHI 6.6.5 | processor and per-core usage, memory, storage totals, network rates | Windows, Linux, macOS |
| /sys/class/hwmon | temperatures, fan speeds, voltages, power, PWM | Linux |
| /sys/class/drm | GPU busy %, VRAM, clocks, fan (amdgpu, i915/xe) | Linux |
| NVML (nvml.dll / libnvidia-ml.so) | NVIDIA usage, VRAM, temperature, clocks, power, fan | Windows, Linux |
| Windows GPU performance counters (PDH) | GPU usage for any vendor, dedicated VRAM in use | Windows |
| Windows processor counters (PDH) | actual clock, ACPI thermal zone temperature | Windows |
| PresentMon (bundled or on the path) | frame rate, frame time, 1% low | Windows |
| MangoHud log | frame rate, frame time | Linux |

A metric this machine cannot provide at all is **NOT SUPPORTED**, with the reason and the interface that was looked
for. A metric that exists but has no figure at this moment is **UNAVAILABLE**. Nothing is filled with a zero.

## Frame rate, with and without PresentMon

Frame rate and frame time need a frame source. On Windows that source is PresentMon, Intel's MIT-licensed capture
tool, which traces presentation through the operating system and touches no game: no injection, no hooking. The
module looks for `PresentMon.exe` beside the application and then on the path, so a bundled copy and a separately
installed copy both work.

When the binary is absent, every frame metric is reported as **NOT AVAILABLE** with that reason and the path that was
searched. It is never reported as zero, and nothing else on the page is affected: the processor, memory, storage and
graphics readings keep coming. On Linux the same role is played by the MangoHud log a game writes while it runs, with
the same rule when no log exists.

Bundling `PresentMon.exe` in the package is the publisher's decision and has not been taken here. Nothing in the code
depends on that decision either way.

## Read-only, deliberately

No clocks, no voltages, no fan curves, no BIOS. Reading a sensor is documented and reversible; changing one is not,
and any future hardware control has to be designed, reviewed and tested separately.

## Engine

`HardwareMonitor` owns one sampling thread for the whole application, so pages, overlay and widgets read the same
sample. It keeps a 600-sample ring per metric for graphs, session min/average/max over every measured sample, the
monitor's own cost per sample, and the alert rules from `hardware-monitor.json`. `AlertEngine` fires once when a
metric stays past its threshold for the sustain window, then holds quiet for the cooldown; an absent reading never
fires. `GameMonitorProfile` gives one game its own overlay metrics, anchor corner, offset, size and opacity, matched
by executable name without case or ".exe".


## Supported sensors, metric by metric

| Metric | Linux | Windows | What it needs on Windows |
|---|---|---|---|
| CPU usage, per-core usage | OSHI, processor ticks | OSHI, processor ticks | nothing beyond the operating system |
| CPU clock | not read yet on Linux | processor performance counter (PDH) | the counter must exist; the nominal frequency has to be reported by the firmware |
| CPU temperature | hwmon (coretemp, k10temp, zenpower) | ACPI thermal zone counter (PDH) | a board whose firmware fills the thermal zone; many desktops do not |
| CPU fan | hwmon | not read | no documented Windows interface exists for an arbitrary board's fan |
| CPU package power | hwmon (RAPL where the kernel exposes it) | not read | needs a vendor interface, not written |
| Memory total, used, available, percent | OSHI | OSHI | nothing |
| GPU usage | amdgpu/i915 sysfs, or NVML | GPU Engine counters (PDH), or NVML | any vendor: the operating system's own counters |
| VRAM used / total | amdgpu sysfs, NVML | GPU Adapter Memory counters, NVML | the counters, or an NVIDIA driver |
| GPU temperature | hwmon, NVML | NVML only | NVIDIA driver; AMD and Intel GPU temperature is **not** read on Windows |
| GPU clock, memory clock | amdgpu clock table, i915 | NVML only | NVIDIA driver |
| GPU power | hwmon, NVML | NVML only | NVIDIA driver |
| GPU fan | hwmon, NVML | NVML only | NVIDIA driver |
| Storage totals | OSHI | OSHI | nothing |
| Storage read/write rate | not read yet | not read yet | would come from the disk performance counters; not implemented |
| Network in/out | OSHI | OSHI | nothing |
| Frame rate, frame time, 1% low, 99th percentile | MangoHud log | PresentMon | the PresentMon binary, bundled or installed |

"Not read yet" and "not read" are deliberate: they are gaps in this build, not claims that the machine cannot provide
the figure. The page shows them as UNAVAILABLE or NOT SUPPORTED accordingly, with the reason.

## What this module does not do, on any machine

- No voltage, clock, power-limit or fan-curve change. Read-only.
- No BIOS access, no driver installation, no service installation.
- No injection, hooking or overlay into another process. The strip is an ordinary always-on-top window.
- No exclusive-fullscreen overlay. A game that owns the display exclusively cannot have an ordinary window drawn over
  it, and the page says so instead of promising otherwise.
- No universal GPU compatibility claim. What a card exposes depends on its driver, and the table above is what the
  code asks for, not a list of cards that have been seen working.

## Hardware compatibility: what has to be tested, and on what

Nothing on the Windows side of this module has been run on real hardware. The Linux side was run on the build machine
(one logical core, no graphics card), which exercises the absence paths and the arithmetic but proves nothing about a
machine that has the sensors.

Before any compatibility statement is made to a customer, the following has to be run on real hardware, with the
readings compared against the vendor's own tool at the same moment:

| Target | Why it is on the list | Evidence to collect |
|---|---|---|
| Windows 11 23H2 or later, desktop, NVIDIA GeForce RTX 30 or 40 series, current Game Ready driver | NVML path, PDH GPU counters, PresentMon capture, overlay over a windowed game | GPU usage, temperature, clocks, power, fan and VRAM next to the NVIDIA app's own panel; frame rate next to the game's own counter |
| Windows 11, desktop, AMD Radeon RX 6000 or 7000 series | the case where GPU usage must come from PDH because there is no vendor library in this build, and where temperature is expected to be NOT SUPPORTED | GPU usage next to Task Manager; confirm that temperature, power and fan report NOT SUPPORTED rather than a figure |
| Windows 11, laptop, Intel Arc or Iris Xe with hybrid graphics | two adapters, so the engine-instance parsing and the busiest-engine rule are actually exercised | which adapter the figure belongs to, and whether the discrete card's work is attributed correctly |
| Windows 10 22H2, any GPU | the older counter set and the older driver model | the same readings, and which of them are absent |
| A machine with no graphics card at all | the NOT SUPPORTED path that a user is most likely to hit | that every GPU row says NOT SUPPORTED with a reason and nothing shows a zero |
| A board whose firmware publishes no thermal zone | the common desktop case for CPU temperature | that CPU temperature says NOT SUPPORTED, not a number |
| A game in exclusive fullscreen and the same game in borderless | the overlay's honest limit | that the strip appears over borderless and does not appear over exclusive fullscreen, and that the page says which |

Until that table has been filled in with results, the honest statement about this module on Windows is: written,
compiled, and **not tested on Windows hardware**.

## Verified here, and not

On this Linux machine (1 logical core, no GPU): 12 metrics measured, 16 NOT SUPPORTED, 6 UNAVAILABLE; one sample costs
about 12.5 ms of one core at a 1 s interval; app heap 3 MB. Alert sustain, cooldown, absence rules and history
arithmetic were exercised and behave as specified.

The Windows routes (PDH GPU and processor counters, NVML, PresentMon) are written and compiled but **unverified on
Windows**: there is no Windows machine with a GPU here. They must be run on real hardware and compared against the
vendor's own tool before anything is claimed about them.
