package app.quetta.extension;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;

/**
 * Pure Android Framework AGSL Liquid Glass shader (Android 13 / API 33+).
 *
 * Optical architecture: displacement-first, blur-second.
 * Informed by open-source Liquid Glass optical specs (squircle SDF, Snell bevel refraction,
 * RGB chromatic dispersion, rotated-disc interior scatter, two-lobe pointer-reactive specular
 * rim, Fresnel edge highlight, and internal fingertip glow). Zero Compose or external deps.
 */
@TargetApi(Build.VERSION_CODES.TIRAMISU)
public final class LiquidGlassShader {

    // Single-pass AGSL program: no dynamic loop bounds, no arrays, premultiplied output.
    private static final String AGSL_SOURCE = ""
            + "uniform shader content;\n"
            + "uniform float2 resolution;\n"
            + "uniform float2 contentSize;\n"
            + "uniform float cornerRadius;\n"
            + "uniform float cornerPower;\n"
            + "uniform float refractBand;\n"
            + "uniform float refractDepth;\n"
            + "uniform float aberration;\n"
            + "uniform float scatterRadius;\n"
            + "uniform float tintAlpha;\n"
            + "uniform float isDark;\n"
            + "uniform float2 lightPos;\n"
            + "uniform float touchGlow;\n"
            + "uniform float2 touchPos;\n"
            + "\n"
            + "float sdSquircle(float2 p, float2 halfSize, float r, float n) {\n"
            + "    float rr = clamp(r, 1.0, min(halfSize.x, halfSize.y));\n"
            + "    float2 inner = max(halfSize - float2(rr), float2(0.0));\n"
            + "    float2 q = abs(p) - inner;\n"
            + "    float2 qp = max(q, float2(0.0)) / rr;\n"
            + "    float pnorm = pow(pow(qp.x, n) + pow(qp.y, n), 1.0 / n);\n"
            + "    float outside = (pnorm - 1.0) * rr;\n"
            + "    float inside = min(max(q.x, q.y), 0.0);\n"
            + "    return inside + outside;\n"
            + "}\n"
            + "\n"
            + "half4 sampleBg(float2 uv) {\n"
            + "    float2 clamped = clamp(uv, float2(0.5), contentSize - float2(0.5));\n"
            + "    return content.eval(clamped);\n"
            + "}\n"
            + "\n"
            + "half3 sampleDispersed(float2 baseUv, float2 n, float disp) {\n"
            + "    float2 scale = contentSize / max(resolution, float2(1.0));\n"
            + "    float2 shift = n * disp * scale;\n"
            + "    half r = sampleBg(baseUv + shift * (1.0 - aberration)).r;\n"
            + "    half g = sampleBg(baseUv + shift).g;\n"
            + "    half b = sampleBg(baseUv + shift * (1.0 + aberration)).b;\n"
            + "    return half3(r, g, b);\n"
            + "}\n"
            + "\n"
            + "half4 main(float2 fragCoord) {\n"
            + "    float2 halfSize = resolution * 0.5;\n"
            + "    float2 p = fragCoord - halfSize;\n"
            + "    float d = sdSquircle(p, halfSize, cornerRadius, cornerPower);\n"
            + "    float edgeAA = 1.0 - smoothstep(-0.75, 0.75, d);\n"
            + "    if (edgeAA <= 0.001) {\n"
            + "        return half4(0.0);\n"
            + "    }\n"
            + "\n"
            + "    // Wide-epsilon analytic SDF normal pointing outward.\n"
            + "    float eps = 1.5;\n"
            + "    float dx = sdSquircle(p + float2(eps, 0.0), halfSize, cornerRadius, cornerPower)\n"
            + "             - sdSquircle(p - float2(eps, 0.0), halfSize, cornerRadius, cornerPower);\n"
            + "    float dy = sdSquircle(p + float2(0.0, eps), halfSize, cornerRadius, cornerPower)\n"
            + "             - sdSquircle(p - float2(0.0, eps), halfSize, cornerRadius, cornerPower);\n"
            + "    float2 n = normalize(float2(dx, dy) + float2(0.0001));\n"
            + "\n"
            + "    // Depth inside glass (0 at rim, positive toward interior).\n"
            + "    float depth = max(-d, 0.0);\n"
            + "    float band = max(refractBand, 1.0);\n"
            + "    float bevelT = clamp(1.0 - depth / band, 0.0, 1.0);\n"
            + "    // Superellipse bevel slope -> Snell-like outward displacement concentrated at rim.\n"
            + "    float lensCurve = pow(bevelT, 2.2);\n"
            + "    float disp = lensCurve * refractDepth;\n"
            + "\n"
            + "    float2 uvScale = contentSize / max(resolution, float2(1.0));\n"
            + "    float2 baseUv = fragCoord * uvScale;\n"
            + "\n"
            + "    // Displacement-first: sharp refracted rim, progressively scattered interior.\n"
            + "    float sc = scatterRadius * (1.0 - lensCurve * 0.85);\n"
            + "    half3 acc = sampleDispersed(baseUv, n, disp) * 2.0;\n"
            + "    float wSum = 2.0;\n"
            + "    if (sc > 0.35) {\n"
            + "        // 12-tap golden-angle disc scatter.\n"
            + "        float2 sPx = sc * uvScale;\n"
            + "        acc += sampleDispersed(baseUv + float2( 0.326,  0.000) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2(-0.340,  0.309) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2( 0.048, -0.562) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2( 0.409,  0.526) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2(-0.733, -0.056) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2( 0.563, -0.580) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2(-0.025,  0.862) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2(-0.629, -0.680) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2( 0.961,  0.146) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2(-0.700,  0.714) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2( 0.015, -1.000) * sPx, n, disp); wSum += 1.0;\n"
            + "        acc += sampleDispersed(baseUv + float2( 0.720,  0.650) * sPx, n, disp); wSum += 1.0;\n"
            + "    }\n"
            + "    half3 col = acc / half(wSum);\n"
            + "\n"
            + "    // Vibrancy boost so refracted color stays alive.\n"
            + "    half lum = dot(col, half3(0.299, 0.587, 0.114));\n"
            + "    col = clamp(mix(half3(lum), col, half(1.22)), half3(0.0), half3(1.0));\n"
            + "\n"
            + "    // Adaptive light/dark tone-mapped glass tint.\n"
            + "    half3 tintColor = isDark > 0.5 ? half3(0.08, 0.09, 0.12) : half3(0.95, 0.97, 1.0);\n"
            + "    col = mix(col, tintColor, half(tintAlpha));\n"
            + "\n"
            + "    // Pointer-reactive two-lobe bevel specular + Fresnel rim (lit, not outlined).\n"
            + "    float2 lDir = normalize((lightPos - fragCoord) + float2(0.001, -1.0));\n"
            + "    float spec1 = pow(max(dot(n, lDir), 0.0), 6.0);\n"
            + "    float spec2 = pow(max(dot(n, -lDir), 0.0), 8.0) * 0.45;\n"
            + "    float fresnel = pow(bevelT, 4.0) * 0.55;\n"
            + "    float rimLine = exp(-depth * 0.95);\n"
            + "    float innerThickness = exp(-pow((depth - 2.5) / 2.2, 2.0)) * 0.25;\n"
            + "    float lightMix = (spec1 * 0.52 + spec2 * 0.28 + fresnel * 0.30 + innerThickness) * bevelT + rimLine * (isDark > 0.5 ? 0.36 : 0.62);\n"
            + "    col = clamp(col + half3(lightMix * (isDark > 0.5 ? 0.85 : 1.0)), half3(0.0), half3(1.0));\n"
            + "\n"
            + "    // Internal fingertip illumination when pressing/dragging.\n"
            + "    if (touchGlow > 0.001) {\n"
            + "        float distT = length(fragCoord - touchPos) / max(min(resolution.x, resolution.y), 24.0);\n"
            + "        float glow = exp(-distT * distT * 2.2) * touchGlow * (isDark > 0.5 ? 0.22 : 0.30);\n"
            + "        col = clamp(col + half3(glow), half3(0.0), half3(1.0));\n"
            + "    }\n"
            + "\n"
            + "    return half4(col * half(edgeAA), half(edgeAA));\n"
            + "}\n";

    private final RuntimeShader shader;

    public LiquidGlassShader() {
        this.shader = new RuntimeShader(AGSL_SOURCE);
    }

    public RuntimeShader getShader() {
        return shader;
    }

    public void updateUniforms(
            Bitmap backdrop,
            float width,
            float height,
            float cornerRadiusPx,
            float refractBandPx,
            float refractDepthPx,
            float aberration,
            float scatterRadiusPx,
            float tintAlpha,
            boolean isDark,
            float lightX,
            float lightY,
            float touchX,
            float touchY,
            float touchGlow
    ) {
        BitmapShader bs = new BitmapShader(backdrop, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setInputShader("content", bs);
        shader.setFloatUniform("resolution", Math.max(1f, width), Math.max(1f, height));
        shader.setFloatUniform("contentSize", Math.max(1f, backdrop.getWidth()), Math.max(1f, backdrop.getHeight()));
        shader.setFloatUniform("cornerRadius", cornerRadiusPx);
        shader.setFloatUniform("cornerPower", 3.4f); // Apple squircle feel
        shader.setFloatUniform("refractBand", refractBandPx);
        shader.setFloatUniform("refractDepth", refractDepthPx);
        shader.setFloatUniform("aberration", aberration);
        shader.setFloatUniform("scatterRadius", scatterRadiusPx);
        shader.setFloatUniform("tintAlpha", tintAlpha);
        shader.setFloatUniform("isDark", isDark ? 1f : 0f);
        shader.setFloatUniform("lightPos", lightX, lightY);
        shader.setFloatUniform("touchPos", touchX, touchY);
        shader.setFloatUniform("touchGlow", touchGlow);
    }

    public RenderEffect asRenderEffect() {
        return RenderEffect.createRuntimeShaderEffect(shader, "content");
    }

    public static boolean isSupported() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU;
    }
}
