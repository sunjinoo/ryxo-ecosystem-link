package com.dsx.tools;

import com.dsx.sensors.GfxApi;

import java.util.List;

/** Headless proof that the graphics API answer is exact where it can be and says what it is when it cannot. */
public final class GfxApiTest {

    private static int failures = 0;

    public static void main(String[] args) {
        // ---- what PresentMon alone can say
        failures += check("D3D9 is DirectX 9", "DirectX 9".equals(GfxApi.fromPresentRuntime("D3D9")));
        failures += check("DXGI is reported as the family it is, not a guess at one member",
                "DirectX 10 or later".equals(GfxApi.fromPresentRuntime("DXGI")));
        failures += check("a runtime this build cannot name gives no answer",
                GfxApi.fromPresentRuntime("Other") == null && GfxApi.fromPresentRuntime(null) == null);

        // ---- what the loaded modules refine it to
        failures += check("one Direct3D module names its version exactly",
                "DirectX 12".equals(GfxApi.fromModules(List.of("d3d12.dll"))));
        failures += check("a path is stripped before the module is matched",
                "DirectX 11".equals(GfxApi.fromModules(List.of("C:\\Windows\\System32\\D3D11.dll"))));
        failures += check("Vulkan is named from its own module",
                "Vulkan".equals(GfxApi.fromModules(List.of("vulkan-1.dll"))));
        failures += check("OpenGL is named from its own module",
                "OpenGL".equals(GfxApi.fromModules(List.of("opengl32.dll"))));
        failures += check("two loaded APIs are both reported rather than one being picked",
                "DirectX 11 or DirectX 12 (both loaded)".equals(GfxApi.fromModules(List.of("d3d11.dll", "d3d12.dll"))));
        failures += check("a program with none of those modules gives no answer",
                GfxApi.fromModules(List.of("kernel32.dll", "user32.dll")) == null);

        // ---- reconciling the two
        failures += check("PresentMon's family is refined by a module that names a member",
                "DirectX 12".equals(GfxApi.reconcile("DirectX 10 or later", "DirectX 12")));
        failures += check("agreement keeps the exact answer",
                "DirectX 9".equals(GfxApi.reconcile("DirectX 9", "DirectX 9")));
        failures += check("PresentMon alone is reported when no module names an API",
                "DirectX 9".equals(GfxApi.reconcile("DirectX 9", null)));
        failures += check("the modules alone are reported when PresentMon said nothing",
                "Vulkan".equals(GfxApi.reconcile(null, "Vulkan")));
        failures += check("a disagreement reports what is loaded, not one of the two silently",
                "DirectX 11".equals(GfxApi.reconcile("DirectX 9", "DirectX 11")));
        failures += check("a module answer is marked as inferred", GfxApi.inferredFromModules("DirectX 10 or later", "DirectX 12"));
        failures += check("PresentMon's own answer is not marked as inferred", !GfxApi.inferredFromModules("DirectX 9", "DirectX 9"));
        failures += check("the page's source line says a module answer was not measured",
                GfxApi.source(null, "Vulkan").contains("not measured"));
        failures += check("the page's source line names PresentMon when PresentMon answered",
                GfxApi.source("DirectX 9", null).contains("PresentRuntime"));
        failures += check("a disagreement is carried into the source line",
                GfxApi.source("DirectX 9", "DirectX 11").contains("DirectX 9"));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
