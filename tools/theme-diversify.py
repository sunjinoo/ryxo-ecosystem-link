#!/usr/bin/env python3
"""Break up theme pairs that read as relatives.

For each theme in catalogue order, if it scores at or above the threshold against any
earlier theme, the later theme is nudged until it separates: first the neutral attributes
(dock, visualiser, motion, widget set), then a palette hue shift, and only then the clock,
using a same-family alternative so the theme still matches the catalogue description.

Scene and layout are left alone here; wallpaper and layout collisions are handled by
assigning distinct scenes, not by silently changing what a theme is.
"""
import importlib.util
import itertools
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
import importlib.util as iu

spec = iu.spec_from_file_location("audit", os.path.join(ROOT, "tools", "differentiation-audit.py"))
audit = iu.module_from_spec(spec)
spec.loader.exec_module(audit)

DOCK = ["FLOATING_GLASS_METAL", "TRANSIT_STRIP", "BOTANICAL_SOFT", "TECHNICAL_COMPACT", "LUXURY_METAL",
        "FROSTED_CLEAN", "PERFORMANCE_BOLD", "WOODEN_LABELLED", "UNDERWATER_FLOAT", "ARCADE_PIXEL",
        "NEARLY_INVISIBLE", "DELICATE_PINK", "HEAVY_RECTANGULAR", "PILL_SOFT", "OPERATIONS_COMPACT",
        "GLASS_GOLD", "PRODUCTIVITY_COMPACT", "DARK_ELECTRIC", "WOODEN_COMPACT", "STREAMLINED_LUMINOUS",
        "BRIGHT_TRANSLUCENT", "WOODEN_REFINED", "NARROW_ELECTRONIC", "DARK_METAL_GOLD", "SUBTLE_FLOAT",
        "COMPACT_DARK_CRIMSON", "GLASS_REFLECTIVE", "GREEN_ACCENTED", "DISCREET_REVEAL", "SIGNATURE_RYXO",
        "TRANSPARENT_BOTTOM", "EDGE_RAIL", "DOCK_TILTED", "MINIMAL_LINE"]
VIZ = ["ORBITAL_RINGS", "EQUALIZER_BARS", "PLANT_WAVES", "SPECTRUM_TRACES", "SOLAR_RAYS", "CRYSTAL_BARS",
       "TELEMETRY_BARS", "AMBER_WAVE", "FLUID_WAVE", "PIXEL_BARS", "THIN_LINE", "PETAL_WAVE", "MECHANICAL_BARS",
       "PASTEL_CURVES", "TACTICAL_TRACE", "LUMINOUS_BOTANICAL", "STUDIO_SPECTRUM", "LIGHTNING_WAVE",
       "WARM_PULSE", "SPATIAL_WAVE", "COASTAL_WAVE", "HI_FI_BARS", "CIRCUIT_SPECTRUM", "CIRCULAR_RINGS",
       "MIST_WAVE", "CRIMSON_STROKES", "CRYSTAL_STRUCTURE", "GREEN_FLOW", "LUMINOUS_PARTICLES", "SIGNATURE_RYXO"]
MOTION = ["STATIC", "CALM", "STANDARD", "QUICK"]
CLOCK_FAMILY = {
    "ANALOG_BOTANICAL": ["ANALOG_SERIF", "ANALOG_WOODEN", "TRADITIONAL_BOLD", "ANTIQUE_SERIF"],
    "ANALOG_SERIF": ["ANALOG_BOTANICAL", "ANALOG_WOODEN", "ANTIQUE_SERIF", "TRADITIONAL_BOLD"],
    "ANALOG_WOODEN": ["ANALOG_SERIF", "ANALOG_BOTANICAL", "ANTIQUE_SERIF"],
    "ANTIQUE_SERIF": ["ANALOG_SERIF", "TRADITIONAL_BOLD", "ANALOG_BOTANICAL"],
    "TRADITIONAL_BOLD": ["ANALOG_SERIF", "ANTIQUE_SERIF", "ANALOG_WOODEN"],
    "MONO_MINIMAL": ["PHANTOM_THIN", "NORDIC_SIMPLE", "TYPO_DELICATE", "TYPO_PRECISE"],
    "PHANTOM_THIN": ["MONO_MINIMAL", "NORDIC_SIMPLE", "THIN_ATMOSPHERIC"],
    "NORDIC_SIMPLE": ["MONO_MINIMAL", "PHANTOM_THIN", "ARCHIVE_PLAIN"],
    "TYPO_DELICATE": ["TYPO_PRECISE", "MONO_MINIMAL", "SUNLIT_TYPO"],
    "TYPO_PRECISE": ["TYPO_DELICATE", "MONO_MINIMAL", "GRID_STRICT"],
    "SEGMENTED_LAYERED": ["SEGMENTED_ELECTRONIC", "SEGMENTED_INDUSTRIAL", "TACTICAL_DIGITAL"],
    "SEGMENTED_ELECTRONIC": ["SEGMENTED_LAYERED", "SEGMENTED_INDUSTRIAL", "STORM_DIGITAL"],
    "SEGMENTED_INDUSTRIAL": ["SEGMENTED_LAYERED", "SEGMENTED_ELECTRONIC", "STORM_DIGITAL"],
    "TACTICAL_DIGITAL": ["SEGMENTED_ELECTRONIC", "STORM_DIGITAL", "FLIGHT_STATUS"],
    "STORM_DIGITAL": ["TACTICAL_DIGITAL", "SEGMENTED_ELECTRONIC", "FLIGHT_STATUS"],
    "CIRCULAR_METALLIC": ["INSTRUMENT_DIAL", "PRESSURE_GAUGE", "IMPERIAL_RING"],
    "INSTRUMENT_DIAL": ["CIRCULAR_METALLIC", "PRESSURE_GAUGE", "REACTOR_RING"],
    "PRESSURE_GAUGE": ["INSTRUMENT_DIAL", "CIRCULAR_METALLIC", "REACTOR_RING"],
    "RING_ASTRONOMICAL": ["ORBITAL_RING", "SIGNATURE_RING", "ORNATE_CELESTIAL"],
    "ORBITAL_RING": ["RING_ASTRONOMICAL", "REACTOR_RING", "SIGNATURE_RING"],
    "IMPERIAL_RING": ["SIGNATURE_RING", "RING_ASTRONOMICAL", "CIRCULAR_METALLIC"],
    "SIGNATURE_RING": ["IMPERIAL_RING", "RING_ASTRONOMICAL", "ORBITAL_RING"],
    "REACTOR_RING": ["ORBITAL_RING", "SPHERE_HOLO", "INSTRUMENT_DIAL"],
    "SPHERE_HOLO": ["REACTOR_RING", "PRISM_SPLIT", "ORBITAL_RING"],
    "PRISM_SPLIT": ["SPHERE_HOLO", "GLASS_LAYERED", "CRYSTAL_STRUCTURE"],
    "GLASS_LAYERED": ["PRISM_SPLIT", "PEARL_SOFT", "THIN_ATMOSPHERIC"],
    "PEARL_SOFT": ["GLASS_LAYERED", "ROUNDED_SOFT", "NORDIC_SIMPLE"],
    "ROUNDED_SOFT": ["PEARL_SOFT", "MONO_MINIMAL", "NORDIC_SIMPLE"],
    "THIN_ATMOSPHERIC": ["PHANTOM_THIN", "MONO_MINIMAL", "PEARL_SOFT"],
    "ORNATE_CELESTIAL": ["RING_ASTRONOMICAL", "IMPERIAL_RING", "ANTIQUE_SERIF"],
    "SUNLIT_TYPO": ["TYPO_DELICATE", "TYPO_PRECISE", "MONO_MINIMAL"],
    "DASHBOARD_RACING": ["FLIGHT_STATUS", "TACTICAL_DIGITAL", "GRID_STRICT"],
    "FLIGHT_STATUS": ["DASHBOARD_RACING", "TACTICAL_DIGITAL", "STORM_DIGITAL"],
    "GRID_STRICT": ["TYPO_PRECISE", "DASHBOARD_RACING", "ARCHIVE_PLAIN"],
    "ARCHIVE_PLAIN": ["GRID_STRICT", "NORDIC_SIMPLE", "MONO_MINIMAL"],
    "PIXEL_DIGITAL": ["SEGMENTED_ELECTRONIC", "GRID_STRICT", "TACTICAL_DIGITAL"],
    "VERTICAL_BAND": ["BILLBOARD_VERTICAL", "GRID_STRICT", "TYPO_PRECISE"],
    "BILLBOARD_VERTICAL": ["VERTICAL_BAND", "TYPO_PRECISE", "GRID_STRICT"],
    "TIMELINE_DUAL": ["GRID_STRICT", "VERTICAL_BAND", "MONO_MINIMAL"],
    "NATURAL_GEOMETRIC": ["ROUNDED_SOFT", "PEARL_SOFT", "MONO_MINIMAL"],
}
WIDGET_POOL = ["WEATHER", "CALENDAR", "TASKS", "NOTES", "CPU", "GPU", "RAM", "STORAGE", "NETWORK",
               "TEMPERATURE", "MEDIA", "MOON_PHASE", "STAR_MAP", "SUN_POSITION", "QUICK_INFO"]


def row_span(text, number):
    m = re.search(r"^    %d: dict\(" % number, text, re.M)
    if not m:
        return None
    start = m.start()
    tail = re.search(r"fonts=\([^)]*\)\),\n", text[start:])
    if not tail:
        return None
    return start, start + tail.end()


def replace_attr(block, attr, value):
    if attr == "widgets":
        return re.sub(r"widgets=\[[^\]]*\]", "widgets=[%s]" % ", ".join('"%s"' % w for w in value), block)
    if attr == "palette":
        return re.sub(r"palette=\([^)]*\)", "palette=(%s)" % ", ".join('"%s"' % c for c in value), block)
    return re.sub(r"\b%s=\"[^\"]*\"" % attr, '%s="%s"' % (attr, value), block, count=1)


def usage(design, numbers, attr):
    counts = {}
    for n in numbers:
        v = design[n][attr]
        if attr == "widgets":
            for w in v:
                counts[w] = counts.get(w, 0) + 1
        else:
            counts[v] = counts.get(v, 0) + 1
    return counts


def hue_shift(hex_colour, deg):
    import colorsys
    h = hex_colour.lstrip("#")
    r, g, b = (int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4))
    hh, ll, ss = colorsys.rgb_to_hls(r, g, b)
    hh = (hh + deg / 360.0) % 1.0
    r, g, b = colorsys.hls_to_rgb(hh, ll, ss)
    return "#%02X%02X%02X" % (round(r * 255), round(g * 255), round(b * 255))


def main():
    threshold = float(sys.argv[1]) if len(sys.argv) > 1 else 0.66
    path = os.path.join(ROOT, "tools", "theme-design.py")
    design = audit.load_design()
    numbers = sorted(design)
    text = open(path, encoding="utf-8").read()
    changes = []

    for n in numbers:
        guard = 0
        while guard < 12:
            guard += 1
            worst, shared = 0.0, []
            for m in numbers:
                if m >= n:
                    break
                score, sh = audit.theme_similarity(design[n], design[m])
                if score > worst:
                    worst, shared, partner = score, sh, m
            if worst < threshold:
                break
            # 1. neutral attributes that carry no meaning from his catalogue text
            for attr, pool in (("dock", DOCK), ("viz", VIZ), ("motion", MOTION)):
                if attr in shared or attr == "dock":
                    counts = usage(design, numbers, attr)
                    options = [v for v in pool if v != design[n][attr]]
                    options.sort(key=lambda v: counts.get(v, 0))
                    for cand in options[:4]:
                        trial = dict(design[n])
                        trial[attr] = cand
                        if all(audit.theme_similarity(trial, design[m])[0] < threshold
                               for m in numbers if m < n):
                            design[n] = trial
                            changes.append((n, attr, cand))
                            break
                    if design[n][attr] != trial[attr]:
                        pass
                    if all(audit.theme_similarity(design[n], design[m])[0] < threshold
                           for m in numbers if m < n):
                        break
            if all(audit.theme_similarity(design[n], design[m])[0] < threshold for m in numbers if m < n):
                continue
            # 2. widget set: swap one non-essential widget for an unused one
            counts = usage(design, numbers, "widgets")
            pool = sorted([w for w in WIDGET_POOL if w not in design[n]["widgets"]], key=lambda w: counts.get(w, 0))
            for w in pool[:5]:
                trial = dict(design[n])
                swappable = [x for x in trial["widgets"] if x not in ("CLOCK", "DATE")]
                if not swappable:
                    break
                victim = max(swappable, key=lambda x: counts.get(x, 0))
                trial["widgets"] = [w if x == victim else x for x in trial["widgets"]]
                if all(audit.theme_similarity(trial, design[m])[0] < threshold for m in numbers if m < n):
                    design[n] = trial
                    changes.append((n, "widgets", "%s->%s" % (victim, w)))
                    break
            if all(audit.theme_similarity(design[n], design[m])[0] < threshold for m in numbers if m < n):
                continue
            # 3. palette hue shift
            for deg in (10, -10, 18, -18, 26, -26):
                trial = dict(design[n])
                trial["palette"] = [trial["palette"][0], trial["palette"][1],
                                    hue_shift(trial["palette"][2], deg), trial["palette"][3], trial["palette"][4]]
                if all(audit.theme_similarity(trial, design[m])[0] < threshold for m in numbers if m < n):
                    design[n] = trial
                    changes.append((n, "palette", "accent hue %+d" % deg))
                    break
            if all(audit.theme_similarity(design[n], design[m])[0] < threshold for m in numbers if m < n):
                continue
            # 4. clock within its own family
            fam = CLOCK_FAMILY.get(design[n]["clock"], [])
            for cand in fam:
                trial = dict(design[n])
                trial["clock"] = cand
                if all(audit.theme_similarity(trial, design[m])[0] < threshold for m in numbers if m < n):
                    design[n] = trial
                    changes.append((n, "clock", cand))
                    break

    # write back
    for n, attr, value in changes:
        span = row_span(text, n)
        if not span:
            print("no row for %d" % n)
            continue
        block = text[span[0]:span[1]]
        text = text[:span[0]] + replace_attr(block, attr, value) + text[span[1]:]
    open(path, "w", encoding="utf-8").write(text)
    print("changes: %d" % len(changes))
    for c in changes:
        print("  %02d  %-8s %s" % c)


if __name__ == "__main__":
    main()
