package com.uwu.animex.ui.player

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings

val VideoEffectsSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

enum class VideoEffectPreset(
    val id: String,
    val displayName: String,
    @param:StringRes val labelRes: Int,
    val animated: Boolean = false,
) {
    OFF("", "Off", R.string.str_video_effect_off),
    ENHANCE_LOW("enhance_low", "Enhance (low)", R.string.str_video_effect_enhance_low),
    ENHANCE_MEDIUM("enhance_medium", "Enhance (medium)", R.string.str_video_effect_enhance_medium),
    ENHANCE_HIGH("enhance_high", "Enhance (high)", R.string.str_video_effect_enhance_high),
    VIVID_COLORS("vivid_colors", "Vivid colors", R.string.str_video_effect_vivid_colors),
    MORE_CONTRAST("more_contrast", "More contrast", R.string.str_video_effect_more_contrast),
    SHARPEN("sharpen", "Sharpen", R.string.str_video_effect_sharpen),
    BRIGHTEN_DARK_SCENES(
        "brighten_dark_scenes",
        "Brighten dark scenes",
        R.string.str_video_effect_brighten_dark_scenes,
    ),
    WARM_COLORS("warm_colors", "Warm colors (less blue light)", R.string.str_video_effect_warm_colors),
    COLOR_BLIND_DEUTERANOPIA(
        "color_blind_deuteranopia",
        "Color blind assist (deuteranopia)",
        R.string.str_video_effect_color_blind_deuteranopia,
    ),
    COLOR_BLIND_PROTANOPIA(
        "color_blind_protanopia",
        "Color blind assist (protanopia)",
        R.string.str_video_effect_color_blind_protanopia,
    ),
    COLOR_BLIND_TRITANOPIA(
        "color_blind_tritanopia",
        "Color blind assist (tritanopia)",
        R.string.str_video_effect_color_blind_tritanopia,
    ),
    BLACK_AND_WHITE("black_and_white", "Black and white", R.string.str_video_effect_black_and_white),
    ALIEN_COLORS("alien_colors", "Alien colors", R.string.str_video_effect_alien_colors),
    ASCII_ART("ascii_art", "ASCII art", R.string.str_video_effect_ascii_art),
    COMIC_BOOK("comic_book", "Comic book", R.string.str_video_effect_comic_book),
    CRT_TV("crt_tv", "CRT TV", R.string.str_video_effect_crt_tv),
    FISHEYE("fisheye", "Fisheye", R.string.str_video_effect_fisheye),
    INVERTED_COLORS("inverted_colors", "Inverted colors", R.string.str_video_effect_inverted_colors),
    KALEIDOSCOPE("kaleidoscope", "Kaleidoscope", R.string.str_video_effect_kaleidoscope, animated = true),
    MIRROR_IMAGE("mirror_image", "Mirror image", R.string.str_video_effect_mirror_image),
    NEON_EDGES("neon_edges", "Neon edges", R.string.str_video_effect_neon_edges, animated = true),
    NIGHT_VISION("night_vision", "Night vision", R.string.str_video_effect_night_vision, animated = true),
    OLD_FILM("old_film", "Old film", R.string.str_video_effect_old_film, animated = true),
    PENCIL_SKETCH("pencil_sketch", "Pencil sketch", R.string.str_video_effect_pencil_sketch, animated = true),
    POP_ART("pop_art", "Pop art", R.string.str_video_effect_pop_art),
    PUZZLE("puzzle", "Puzzle", R.string.str_video_effect_puzzle, animated = true),
    RAINBOW("rainbow", "Rainbow", R.string.str_video_effect_rainbow, animated = true),
    RETRO_HANDHELD("retro_handheld", "Retro handheld", R.string.str_video_effect_retro_handheld),
    RETRO_PC("retro_pc", "Retro PC", R.string.str_video_effect_retro_pc),
    THERMAL_CAMERA("thermal_camera", "Thermal camera", R.string.str_video_effect_thermal_camera),
    TILT_SHIFT("tilt_shift", "Tilt-shift (miniature)", R.string.str_video_effect_tilt_shift),
    TINY_PLANET("tiny_planet", "Tiny planet", R.string.str_video_effect_tiny_planet, animated = true),
    UNDERWATER("underwater", "Underwater", R.string.str_video_effect_underwater, animated = true),
    VHS_TAPE("vhs_tape", "VHS tape", R.string.str_video_effect_vhs_tape, animated = true),
    VIDEO_WALL("video_wall", "Video wall", R.string.str_video_effect_video_wall),
    ;

    val label: String
        get() = AppStrings.get(labelRes).ifBlank { displayName }

    companion object {
        fun fromId(id: String?): VideoEffectPreset =
            if (id.isNullOrBlank()) {
                OFF
            } else {
                entries.firstOrNull { it.id == id } ?: OFF
            }
    }
}

object VideoEffectShaders {
    private const val AGSL_HEADER = """
uniform shader uInput;
uniform float2 uResolution;
uniform float uTime;

const float PI = 3.14159265;

float3 pick(float2 uv) {
    uv = clamp(uv, 0.0, 1.0);
    float2 coord = float2(uv.x, 1.0 - uv.y) * uResolution;
    return float3(uInput.eval(coord).rgb);
}

float luma(float3 c) {
    return dot(c, float3(0.2126, 0.7152, 0.0722));
}

float rand(float2 co) {
    return fract(sin(dot(co, float2(12.9898, 78.233))) * 43758.5453);
}

float vignette(float2 uv, float strength) {
    float2 d = uv - 0.5;
    return clamp(1.0 - dot(d, d) * strength, 0.0, 1.0);
}

float3 adjustSaturation(float3 c, float amount) {
    return clamp(mix(float3(luma(c)), c, amount), 0.0, 1.0);
}

float3 hueRotate(float3 c, float angle) {
    const float3 k = float3(0.57735);
    float cosAngle = cos(angle);
    return c * cosAngle + cross(k, c) * sin(angle) + k * dot(k, c) * (1.0 - cosAngle);
}

float3 hue(float h) {
    return clamp(abs(mod(h * 6.0 + float3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0);
}

float edges(float2 uv, float width) {
    float2 px = width / max(uResolution, float2(1.0));
    float tl = luma(pick(uv + float2(-px.x, px.y)));
    float t = luma(pick(uv + float2(0.0, px.y)));
    float tr = luma(pick(uv + float2(px.x, px.y)));
    float l = luma(pick(uv + float2(-px.x, 0.0)));
    float r = luma(pick(uv + float2(px.x, 0.0)));
    float bl = luma(pick(uv + float2(-px.x, -px.y)));
    float b = luma(pick(uv + float2(0.0, -px.y)));
    float br = luma(pick(uv + float2(px.x, -px.y)));
    float gx = tr + 2.0 * r + br - tl - 2.0 * l - bl;
    float gy = tl + 2.0 * t + tr - bl - 2.0 * b - br;
    return length(float2(gx, gy));
}

float3 contrast(float3 c, float amount) {
    return mix(c, c * c * (3.0 - 2.0 * c), amount);
}

float2 centered(float2 uv) {
    return (uv - 0.5) * float2(uResolution.x / max(uResolution.y, 1.0), 1.0);
}

float2 uncentered(float2 p) {
    return p / float2(uResolution.x / max(uResolution.y, 1.0), 1.0) + 0.5;
}

float2 rotate(float2 p, float angle) {
    float c = cos(angle);
    float s = sin(angle);
    return float2(c * p.x - s * p.y, s * p.x + c * p.y);
}
"""

    private const val AGSL_FOOTER = """
half4 main(float2 fragCoord) {
    float2 safeRes = max(uResolution, float2(1.0));
    float2 uv = float2(fragCoord.x / safeRes.x, 1.0 - fragCoord.y / safeRes.y);
    float3 color = clamp(customEffect(uv), 0.0, 1.0);
    return half4(half3(color), 1.0);
}
"""

    private fun enhanceBody(strength: String): String =
        """
float3 myVivid(float3 c) {
    float saturation = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
    return adjustSaturation(c, 1.15 + 0.5 * (1.0 - smoothstep(0.0, 0.5, saturation)));
}

float3 customEffect(float2 uv) {
    float strength = $strength;
    float2 px = 1.0 / max(uResolution, float2(1.0));
    float3 c = pick(uv);
    float3 blur = (pick(uv + float2(px.x, 0.0)) + pick(uv - float2(px.x, 0.0))
        + pick(uv + float2(0.0, px.y)) + pick(uv - float2(0.0, px.y))) * 0.25;
    c = clamp(c + (c - blur) * 0.4 * strength, 0.0, 1.0);
    c = mix(c, myVivid(c), strength);
    return contrast(c, 0.25 * strength);
}
"""

    fun buildAgslSource(preset: VideoEffectPreset): String? {
        val body = shaderBody(preset) ?: return null
        return AGSL_HEADER + body + AGSL_FOOTER
    }

    private fun shaderBody(preset: VideoEffectPreset): String? =
        when (preset) {
            VideoEffectPreset.OFF -> null
            VideoEffectPreset.ENHANCE_LOW -> enhanceBody("0.33")
            VideoEffectPreset.ENHANCE_MEDIUM -> enhanceBody("0.67")
            VideoEffectPreset.ENHANCE_HIGH -> enhanceBody("1.0")
            VideoEffectPreset.VIVID_COLORS ->
                """
float3 customEffect(float2 uv) {
    float3 c = pick(uv);
    float saturation = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
    return adjustSaturation(c, 1.15 + 0.5 * (1.0 - smoothstep(0.0, 0.5, saturation)));
}
"""
            VideoEffectPreset.MORE_CONTRAST ->
                """
float3 customEffect(float2 uv) {
    return contrast(pick(uv), 0.55);
}
"""
            VideoEffectPreset.SHARPEN ->
                """
float3 customEffect(float2 uv) {
    float amount = 0.7;
    float2 px = 1.0 / max(uResolution, float2(1.0));
    float3 c = pick(uv);
    float3 blur = (pick(uv + float2(px.x, 0.0)) + pick(uv - float2(px.x, 0.0))
        + pick(uv + float2(0.0, px.y)) + pick(uv - float2(0.0, px.y))) * 0.25;
    return clamp(c + (c - blur) * amount, 0.0, 1.0);
}
"""
            VideoEffectPreset.BRIGHTEN_DARK_SCENES ->
                """
float3 customEffect(float2 uv) {
    float3 c = pick(uv);
    float l = max(luma(c), 0.001);
    float brightened = mix(pow(l, 0.6), l, smoothstep(0.2, 0.7, l));
    float brightest = max(c.r, max(c.g, c.b));
    return c * min(min(brightened / l, 1.0 / max(brightest, 0.001)), 4.0);
}
"""
            VideoEffectPreset.WARM_COLORS ->
                """
float3 customEffect(float2 uv) {
    return pick(uv) * float3(1.0, 0.86, 0.66);
}
"""
            VideoEffectPreset.COLOR_BLIND_DEUTERANOPIA ->
                """
float3 customEffect(float2 uv) {
    float3 c = pick(uv);
    float3 simulated = float3(
        dot(c, float3(0.367322, 0.860646, -0.227968)),
        dot(c, float3(0.280085, 0.672501, 0.047413)),
        dot(c, float3(-0.011820, 0.042940, 0.968881)));
    float3 error = c - simulated;
    return clamp(c + float3(0.0, 0.7 * error.r + error.g, 0.7 * error.r + error.b), 0.0, 1.0);
}
"""
            VideoEffectPreset.COLOR_BLIND_PROTANOPIA ->
                """
float3 customEffect(float2 uv) {
    float3 c = pick(uv);
    float3 simulated = float3(
        dot(c, float3(0.152286, 1.052583, -0.204868)),
        dot(c, float3(0.114503, 0.786281, 0.099216)),
        dot(c, float3(-0.003882, -0.048116, 1.051998)));
    float3 error = c - simulated;
    return clamp(c + float3(0.0, 0.7 * error.r + error.g, 0.7 * error.r + error.b), 0.0, 1.0);
}
"""
            VideoEffectPreset.COLOR_BLIND_TRITANOPIA ->
                """
float3 customEffect(float2 uv) {
    float3 c = pick(uv);
    float3 simulated = float3(
        dot(c, float3(1.255528, -0.076749, -0.178779)),
        dot(c, float3(-0.078411, 0.930809, 0.147602)),
        dot(c, float3(0.004733, 0.691367, 0.303900)));
    float3 error = c - simulated;
    return clamp(c + float3(error.r + 0.7 * error.b, error.g + 0.7 * error.b, 0.0), 0.0, 1.0);
}
"""
            VideoEffectPreset.BLACK_AND_WHITE ->
                """
float3 customEffect(float2 uv) {
    return float3(luma(pick(uv)));
}
"""
            VideoEffectPreset.ALIEN_COLORS ->
                """
float3 customEffect(float2 uv) {
    return adjustSaturation(pick(uv).brg, 1.3);
}
"""
            VideoEffectPreset.ASCII_ART ->
                """
float2 myGlyph(float level) {
    if (level < 0.5) return float2(0.0, 0.0);
    if (level < 1.5) return float2(0.0, 128.0);
    if (level < 2.5) return float2(128.0, 4.0);
    if (level < 3.5) return float2(14336.0, 0.0);
    if (level < 4.5) return float2(14464.0, 4.0);
    if (level < 5.5) return float2(448.0, 14.0);
    if (level < 6.5) return float2(4565.0, 686.0);
    if (level < 7.5) return float2(4467.0, 826.0);
    if (level < 8.5) return float2(11242.0, 351.0);
    return float2(30254.0, 973.0);
}

float3 customEffect(float2 uv) {
    float dotSize = max(1.0, floor(uResolution.x / 480.0));
    float2 cellSize = float2(6.0, 7.0) * dotSize;
    float2 p = float2(uv.x, 1.0 - uv.y) * uResolution;
    float2 cell = floor(p / cellSize);
    float2 local = floor(mod(p, cellSize) / dotSize);
    float2 center = (cell + 0.5) * cellSize / max(uResolution, float2(1.0));
    float l = clamp((luma(pick(float2(center.x, 1.0 - center.y))) - 0.04) * 1.2, 0.0, 1.0);
    float row = local.y - 1.0;
    if (local.x > 4.0 || row < 0.0 || row > 4.0) return float3(0.0);
    float2 bitmap = myGlyph(floor(l * 9.999));
    float bits = row < 3.0 ? bitmap.x : bitmap.y;
    float index = (row < 3.0 ? row : row - 3.0) * 5.0 + local.x;
    float on = mod(floor(bits / exp2(index)), 2.0);
    return float3(0.2, 1.0, 0.35) * on * (0.55 + 0.45 * l);
}
"""
            VideoEffectPreset.COMIC_BOOK ->
                """
float3 customEffect(float2 uv) {
    float3 c = adjustSaturation(pick(uv), 1.5);
    float l = luma(c);
    float steps = l * 5.0;
    float level = (floor(steps) + smoothstep(0.8, 1.0, fract(steps)) + 1.0) / 5.0;
    float3 flatColor = clamp(c * level / max(l, 0.04), 0.0, 1.0);
    float dotSize = max(3.0, floor(uResolution.x / 140.0));
    float2 p = uv * uResolution / dotSize;
    float2 grid = fract(float2(p.x + p.y, p.y - p.x) * 0.7071) - 0.5;
    float radius = 0.45 * smoothstep(0.6, 1.0, 1.0 - l);
    float halftone = 1.0 - smoothstep(radius - 0.08, radius + 0.08, length(grid));
    flatColor *= 1.0 - 0.35 * halftone;
    float ink = smoothstep(0.3, 0.6, edges(uv, 2.0));
    return mix(flatColor, float3(0.03), ink);
}
"""
            VideoEffectPreset.CRT_TV ->
                """
float3 customEffect(float2 uv) {
    float2 cc = uv - 0.5;
    float2 curved = uv + cc * dot(cc, cc) * 0.35;
    if (curved.x < 0.0 || curved.x > 1.0 || curved.y < 0.0 || curved.y > 1.0) return float3(0.0);
    float3 c = pick(curved);
    float lineSize = max(2.0, floor(uResolution.y / 240.0));
    float scanline = 0.7 + 0.3 * abs(sin(curved.y * uResolution.y * PI / lineSize));
    float column = mod(uv.x * uResolution.x, 3.0);
    float3 mask = column < 1.0
        ? float3(1.0, 0.7, 0.7)
        : (column < 2.0 ? float3(0.7, 1.0, 0.7) : float3(0.7, 0.7, 1.0));
    float2 edge = smoothstep(0.0, 0.03, curved) * smoothstep(0.0, 0.03, 1.0 - curved);
    return clamp(c * scanline * mask * 1.35 * edge.x * edge.y * vignette(uv, 0.8), 0.0, 1.0);
}
"""
            VideoEffectPreset.FISHEYE ->
                """
float3 customEffect(float2 uv) {
    float2 p = centered(uv);
    float radius = 0.45 * length(float2(uResolution.x / max(uResolution.y, 1.0), 1.0));
    float r = length(p) / max(radius, 0.001);
    if (r < 1.0) p *= mix(0.45, 1.0, r * r);
    return pick(uncentered(p));
}
"""
            VideoEffectPreset.INVERTED_COLORS ->
                """
float3 customEffect(float2 uv) {
    return 1.0 - pick(uv);
}
"""
            VideoEffectPreset.KALEIDOSCOPE ->
                """
float3 customEffect(float2 uv) {
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    float2 p = uv - 0.5;
    p.x *= aspect;
    float radius = length(p);
    float segment = PI / 3.0;
    float angle = mod(atan(p.y, p.x) + uTime * 0.2, segment);
    angle = abs(angle - segment * 0.5);
    p = radius * float2(cos(angle), sin(angle));
    p.x /= aspect;
    float2 mirrored = 1.0 - abs(1.0 - mod(p + 0.5, 2.0));
    return pick(mirrored);
}
"""
            VideoEffectPreset.MIRROR_IMAGE ->
                """
float3 customEffect(float2 uv) {
    return pick(float2(1.0 - uv.x, uv.y));
}
"""
            VideoEffectPreset.NEON_EDGES ->
                """
float3 customEffect(float2 uv) {
    float edge = smoothstep(0.08, 0.5, edges(uv, 1.5));
    return hue(uv.x * 0.5 + uv.y * 0.5 + uTime * 0.15) * edge * 1.4;
}
"""
            VideoEffectPreset.NIGHT_VISION ->
                """
float3 customEffect(float2 uv) {
    float l = pow(max(luma(pick(uv)), 0.0001), 0.65) * 1.3;
    float noise = (rand(uv * 900.0 + floor(uTime * 30.0)) - 0.5) * 0.18;
    float scanline = 0.88 + 0.12 * sin((1.0 - uv.y) * uResolution.y * 2.0);
    float3 c = float3(0.12, 1.0, 0.22) * (l + noise) * scanline;
    return clamp(c * vignette(uv, 2.6), 0.0, 1.0);
}
"""
            VideoEffectPreset.OLD_FILM ->
                """
float3 customEffect(float2 uv) {
    float3 c = pick(uv);
    float3 sepia = float3(
        dot(c, float3(0.393, 0.769, 0.189)),
        dot(c, float3(0.349, 0.686, 0.168)),
        dot(c, float3(0.272, 0.534, 0.131)));
    float frame = floor(uTime * 18.0);
    float grain = (rand(uv * 1000.0 + frame) - 0.5) * 0.12;
    float flicker = 0.94 + 0.06 * rand(float2(frame, 7.0));
    return clamp((sepia + grain) * flicker * vignette(uv, 1.8), 0.0, 1.0);
}
"""
            VideoEffectPreset.PENCIL_SKETCH ->
                """
float3 customEffect(float2 uv) {
    float l = luma(pick(uv));
    float line = smoothstep(0.1, 0.45, edges(uv, 1.0));
    float2 p = uv * uResolution;
    float spacing = max(4.0, floor(uResolution.x / 150.0));
    float frame = floor(uTime * 8.0);
    float wobble = 1.5 * sin(p.y * 0.05 + frame);
    float offset = rand(float2(frame, 3.0)) * spacing;
    float d1 = abs(fract((p.x + p.y + wobble + offset) / spacing) - 0.5) * 2.0;
    float d2 = abs(fract((p.x - p.y - wobble + offset) / spacing) - 0.5) * 2.0;
    float hatch1 = (1.0 - smoothstep(0.15, 0.4, d1)) * smoothstep(0.6, 0.3, l);
    float hatch2 = (1.0 - smoothstep(0.15, 0.4, d2)) * smoothstep(0.35, 0.1, l);
    float grain = (rand(floor(p)) - 0.5) * 0.06;
    float value = 1.0 - 0.15 * (1.0 - l) - 0.85 * line - 0.4 * hatch1 - 0.4 * hatch2 + grain;
    return mix(float3(0.22, 0.22, 0.25), float3(0.97, 0.95, 0.89), clamp(value, 0.0, 1.0));
}
"""
            VideoEffectPreset.POP_ART ->
                """
float3 customEffect(float2 uv) {
    float3 c = adjustSaturation(pick(uv), 1.8);
    return floor(c * 3.0 + 0.5) / 3.0;
}
"""
            VideoEffectPreset.PUZZLE ->
                """
float3 customEffect(float2 uv) {
    float cycle = floor(uTime / 10.0);
    float phase = fract(uTime / 10.0);
    float k = 3.0 + 2.0 * floor(rand(float2(cycle, 1.0)) * 6.0);
    float offset = floor(rand(float2(cycle, 2.0)) * 16.0);
    float3 result = float3(0.05);
    bool found = false;
    for (int i = 0; i < 16; i++) {
        float j = float(i);
        float delay = rand(float2(j, cycle)) * 0.08;
        float scatter = smoothstep(0.2 + delay, 0.3 + delay, phase)
            - smoothstep(0.65 + delay, 0.75 + delay, phase);
        float away = mod(j * k + offset, 16.0);
        float2 home = float2(mod(j, 4.0), floor(j / 4.0));
        float2 pos = mix(home, float2(mod(away, 4.0), floor(away / 4.0)), scatter) / 4.0;
        float2 local = (uv - pos) * 4.0;
        if (local.x >= 0.0 && local.x < 1.0 && local.y >= 0.0 && local.y < 1.0) {
            bool moving = scatter > 0.0 && scatter < 1.0;
            if (!found || moving) {
                float edge = min(min(local.x, 1.0 - local.x), min(local.y, 1.0 - local.y));
                float outline = mix(1.0, smoothstep(0.0, 0.02, edge), min(scatter * 4.0, 1.0));
                result = pick((home + local) / 4.0) * outline;
                found = true;
            }
        }
    }
    return result;
}
"""
            VideoEffectPreset.RAINBOW ->
                """
float3 customEffect(float2 uv) {
    return clamp(hueRotate(adjustSaturation(pick(uv), 1.4), uTime * 1.2), 0.0, 1.0);
}
"""
            VideoEffectPreset.RETRO_HANDHELD ->
                """
float3 customEffect(float2 uv) {
    float pixel = max(1.0, floor(uResolution.x / 160.0));
    float2 cell = floor(uv * uResolution / pixel);
    float2 cellUv = (cell + 0.5) * pixel / max(uResolution, float2(1.0));
    float l = luma(pick(cellUv));
    float2 dither = mod(cell, 2.0);
    float threshold = dither.x * 0.5 + dither.y * 0.25 - 0.375;
    float level = clamp(floor(l * 3.999 + threshold), 0.0, 3.0);
    if (level < 0.5) return float3(0.06, 0.22, 0.06);
    if (level < 1.5) return float3(0.19, 0.38, 0.19);
    if (level < 2.5) return float3(0.55, 0.67, 0.06);
    return float3(0.61, 0.74, 0.06);
}
"""
            VideoEffectPreset.RETRO_PC ->
                """
float myBayer2(float2 a) {
    a = mod(floor(a), 2.0);
    return fract(dot(a, float2(0.5, a.y * 0.75)));
}

float myBayer4(float2 a) {
    return myBayer2(0.5 * a) * 0.25 + myBayer2(a);
}

void myCloserColor(float3 c, float3 color, inout float best, inout float3 result) {
    float3 diff = c - color / 255.0;
    float d = dot(diff * diff, float3(2.0, 4.0, 3.0));
    if (d < best) {
        best = d;
        result = color / 255.0;
    }
}

float3 customEffect(float2 uv) {
    float pixel = max(1.0, floor(uResolution.x / 320.0));
    float2 cell = floor(uv * uResolution / pixel);
    float3 c = adjustSaturation(pick((cell + 0.5) * pixel / max(uResolution, float2(1.0))), 1.2);
    c += (myBayer4(cell) - 0.47) * 0.2;
    float best = 100.0;
    float3 result = float3(0.0);
    myCloserColor(c, float3(0.0, 0.0, 0.0), best, result);
    myCloserColor(c, float3(34.0, 32.0, 52.0), best, result);
    myCloserColor(c, float3(69.0, 40.0, 60.0), best, result);
    myCloserColor(c, float3(102.0, 57.0, 49.0), best, result);
    myCloserColor(c, float3(143.0, 86.0, 59.0), best, result);
    myCloserColor(c, float3(223.0, 113.0, 38.0), best, result);
    myCloserColor(c, float3(217.0, 160.0, 102.0), best, result);
    myCloserColor(c, float3(238.0, 195.0, 154.0), best, result);
    myCloserColor(c, float3(251.0, 242.0, 54.0), best, result);
    myCloserColor(c, float3(153.0, 229.0, 80.0), best, result);
    myCloserColor(c, float3(106.0, 190.0, 48.0), best, result);
    myCloserColor(c, float3(55.0, 148.0, 110.0), best, result);
    myCloserColor(c, float3(75.0, 105.0, 47.0), best, result);
    myCloserColor(c, float3(82.0, 75.0, 36.0), best, result);
    myCloserColor(c, float3(50.0, 60.0, 57.0), best, result);
    myCloserColor(c, float3(63.0, 63.0, 116.0), best, result);
    myCloserColor(c, float3(48.0, 96.0, 130.0), best, result);
    myCloserColor(c, float3(91.0, 110.0, 225.0), best, result);
    myCloserColor(c, float3(99.0, 155.0, 255.0), best, result);
    myCloserColor(c, float3(95.0, 205.0, 228.0), best, result);
    myCloserColor(c, float3(203.0, 219.0, 252.0), best, result);
    myCloserColor(c, float3(255.0, 255.0, 255.0), best, result);
    myCloserColor(c, float3(155.0, 173.0, 183.0), best, result);
    myCloserColor(c, float3(132.0, 126.0, 135.0), best, result);
    myCloserColor(c, float3(105.0, 106.0, 106.0), best, result);
    myCloserColor(c, float3(89.0, 86.0, 82.0), best, result);
    myCloserColor(c, float3(118.0, 66.0, 138.0), best, result);
    myCloserColor(c, float3(172.0, 50.0, 50.0), best, result);
    myCloserColor(c, float3(217.0, 87.0, 99.0), best, result);
    myCloserColor(c, float3(215.0, 123.0, 186.0), best, result);
    myCloserColor(c, float3(143.0, 151.0, 74.0), best, result);
    myCloserColor(c, float3(138.0, 111.0, 48.0), best, result);
    return result;
}
"""
            VideoEffectPreset.THERMAL_CAMERA ->
                """
float3 customEffect(float2 uv) {
    float t = clamp(luma(pick(uv)), 0.0, 1.0) * 5.0;
    if (t < 1.0) return mix(float3(0.0, 0.0, 0.1), float3(0.25, 0.0, 0.6), t);
    if (t < 2.0) return mix(float3(0.25, 0.0, 0.6), float3(0.9, 0.0, 0.45), t - 1.0);
    if (t < 3.0) return mix(float3(0.9, 0.0, 0.45), float3(1.0, 0.45, 0.0), t - 2.0);
    if (t < 4.0) return mix(float3(1.0, 0.45, 0.0), float3(1.0, 0.95, 0.2), t - 3.0);
    return mix(float3(1.0, 0.95, 0.2), float3(1.0), t - 4.0);
}
"""
            VideoEffectPreset.TILT_SHIFT ->
                """
float3 customEffect(float2 uv) {
    float blur = smoothstep(0.12, 0.45, abs(uv.y - 0.5)) * 0.012;
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    float3 sum = float3(0.0);
    for (int i = 0; i < 16; i++) {
        float fi = float(i);
        float r = sqrt((fi + 0.5) / 16.0) * blur;
        float a = fi * 2.39996;
        sum += pick(uv + float2(cos(a) / aspect, sin(a)) * r);
    }
    return contrast(adjustSaturation(sum / 16.0, 1.4), 0.2);
}
"""
            VideoEffectPreset.TINY_PLANET ->
                """
float3 customEffect(float2 uv) {
    float2 p = centered(uv);
    float angle = atan(p.x, -p.y) / (2.0 * PI) + 0.5 + uTime * 0.02;
    return pick(float2(abs(fract(angle) * 2.0 - 1.0), length(p) * 2.0));
}
"""
            VideoEffectPreset.UNDERWATER ->
                """
float3 customEffect(float2 uv) {
    float2 wave = float2(sin(uv.y * 22.0 + uTime * 2.0), cos(uv.x * 18.0 + uTime * 1.6)) * 0.006;
    return clamp(pick(uv + wave) * float3(0.7, 0.92, 1.1), 0.0, 1.0);
}
"""
            VideoEffectPreset.VHS_TAPE ->
                """
float3 customEffect(float2 uv) {
    float frame = floor(uTime * 30.0);
    float row = floor(uv.y * 240.0);
    float shift = (rand(float2(row, frame)) - 0.5) * 0.002;
    float r = pick(uv + float2(shift + 0.004, 0.0)).r;
    float g = pick(uv + float2(shift, 0.0)).g;
    float b = pick(uv + float2(shift - 0.004, 0.0)).b;
    float3 c = adjustSaturation(float3(r, g, b), 0.8);
    c += (rand(uv * 700.0 + frame) - 0.5) * 0.08;
    c *= 0.92 + 0.08 * step(0.5, fract((1.0 - uv.y) * uResolution.y * 0.25));
    return clamp(c, 0.0, 1.0);
}
"""
            VideoEffectPreset.VIDEO_WALL ->
                """
float3 customEffect(float2 uv) {
    float2 tile = fract(uv * 3.0);
    float2 border = 12.0 / max(uResolution, float2(1.0));
    float2 inside = step(border, tile) * step(border, 1.0 - tile);
    return pick(tile) * inside.x * inside.y;
}
"""
        }
}

internal class VideoEffectApplier {
    private var cachedPreset: VideoEffectPreset = VideoEffectPreset.OFF
    private var cachedShader: Any? = null

    fun apply(
        targetView: View,
        preset: VideoEffectPreset,
        timeSec: Float = 0f,
    ) {
        if (!VideoEffectsSupported) return
        applyApi33(targetView, preset, timeSec)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun applyApi33(
        targetView: View,
        preset: VideoEffectPreset,
        timeSec: Float,
    ) {
        if (preset == VideoEffectPreset.OFF) {
            cachedPreset = VideoEffectPreset.OFF
            cachedShader = null
            targetView.setRenderEffect(null)
            return
        }
        val width = targetView.width
        val height = targetView.height
        if (width <= 0 || height <= 0) return

        val shader =
            if (cachedPreset == preset && cachedShader is RuntimeShader) {
                cachedShader as RuntimeShader
            } else {
                val source = VideoEffectShaders.buildAgslSource(preset) ?: run {
                    targetView.setRenderEffect(null)
                    return
                }
                val compiled = runCatching { RuntimeShader(source) }.getOrNull() ?: run {
                    cachedPreset = VideoEffectPreset.OFF
                    cachedShader = null
                    targetView.setRenderEffect(null)
                    return
                }
                cachedPreset = preset
                cachedShader = compiled
                compiled
            }

        runCatching {
            shader.setFloatUniform("uResolution", width.toFloat(), height.toFloat())
            shader.setFloatUniform("uTime", timeSec % 600f)
            targetView.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "uInput"))
        }.onFailure {
            targetView.setRenderEffect(null)
        }
    }
}
