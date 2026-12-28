package circolareplus.design

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared AGSL/SkSL shader for true Liquid Glass rim refraction and subtle RGB chromatic dispersion.
 * Compatible with both Android RuntimeShader (AGSL, API 33+) and iOS Skia RuntimeEffect (SkSL).
 * Strictly preserves premultiplied alpha so edges never bloom or darken unexpectedly.
 */
internal const val LIQUID_GLASS_REFRACTION_SHADER = """
uniform shader content;
uniform vec2 uSize;
uniform float uCornerRadius;
uniform float uRimWidth;
uniform float uRefraction;
uniform float uChromatic;
uniform float uSpecular;
uniform float uDark;

half4 main(vec2 fragCoord) {
    vec2 halfSize = uSize * 0.5;
    vec2 p = fragCoord - halfSize;
    float r = min(uCornerRadius, min(halfSize.x, halfSize.y));
    vec2 innerHalf = max(halfSize - vec2(r), vec2(0.0));
    vec2 q = abs(p) - innerHalf;
    float d = length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - r;

    if (d > 0.0) {
        return content.eval(fragCoord);
    }

    float rimW = max(uRimWidth, 1.0);
    float distIn = -d;
    float t = clamp(1.0 - distIn / rimW, 0.0, 1.0);

    // Smooth curved meniscus profile: steep optical bend at the glass lip, flat in the center.
    float lens = t * t * (2.2 - 1.2 * t);

    vec2 sgn = vec2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
    vec2 n = vec2(0.0, -1.0);
    if (q.x > 0.0 && q.y > 0.0) {
        float len = max(length(q), 0.0001);
        n = (q / len) * sgn;
    } else if (q.x > q.y) {
        n = vec2(sgn.x, 0.0);
    } else {
        n = vec2(0.0, sgn.y);
    }

    vec2 maxCoord = max(uSize - vec2(0.5), vec2(0.5));
    vec2 disp = -n * lens * uRefraction;
    vec2 dispC = -n * lens * uChromatic;

    vec2 uvG = clamp(fragCoord + disp, vec2(0.5), maxCoord);
    vec2 uvR = clamp(fragCoord + disp - dispC, vec2(0.5), maxCoord);
    vec2 uvB = clamp(fragCoord + disp + dispC, vec2(0.5), maxCoord);

    half4 g = content.eval(uvG);
    half rCh = content.eval(uvR).r;
    half bCh = content.eval(uvB).b;
    vec3 col = vec3(float(rCh), float(g.g), float(bCh));

    float rimLight = max(dot(n, normalize(vec2(-0.45, -0.89))), 0.0);
    float bounceLight = max(dot(n, normalize(vec2(0.42, 0.91))), 0.0) * 0.55;
    float t2 = t * t;
    float edgeBand = t2 * t2;
    float spec = (rimLight + bounceLight) * edgeBand * uSpecular;

    float a = float(g.a);
    float outA = max(a, 0.001);
    float depthShade = (1.0 - uDark) * (0.045 * max(n.y, 0.0) * t2);
    col = clamp(col * (1.0 - depthShade) + vec3(spec) * outA, vec3(0.0), vec3(outA));

    return half4(half3(col), g.a);
}
"""

/**
 * Applies real-time optical edge refraction to the backdrop layer behind Liquid Glass controls.
 * Active on native apps (Android 13+ AGSL, iOS Skia SkSL); no-op on Web and older Android versions.
 */
@Composable
expect fun Modifier.liquidGlassRefraction(
    shape: Shape,
    cornerRadius: Dp,
    rimWidth: Dp = 18.dp,
    refraction: Dp = 13.dp,
    chromatic: Dp = 1.6.dp,
    specular: Float = 0.24f
): Modifier

/**
 * Dual-layer floating elevation shadow for the native Liquid Glass bar so the pill sits cleanly
 * in 3D space above scrolling content (wider ambient halo + tighter grounding shadow).
 */
@Composable
fun Modifier.ailaLiquidGlassBarShadow(shape: Shape): Modifier {
    val dark = AppTheme.isDarkMode
    val ambient = if (dark) Color(0x80000000) else Color(0x241B2E7A)
    val spot = if (dark) Color(0xA6000000) else Color(0x361B2E7A)
    return this
        .shadow(elevation = if (dark) 22.dp else 18.dp, shape = shape, clip = false, ambientColor = ambient, spotColor = spot)
        .shadow(elevation = if (dark) 6.dp else 5.dp, shape = shape, clip = false, ambientColor = Color.Transparent, spotColor = if (dark) Color(0x66000000) else Color(0x1F0F172A))
}

/**
 * Renders 3D convex glass optics (dome volume shading, curved meniscus top glint, bottom internal
 * caustic bounce, inset thickness bevel, and crisp outer Fresnel rim) over the blurred backdrop.
 * Uses only KMP-safe draw primitives (drawRect, drawCircle, Modifier.border) — zero drawRoundRect/drawArc.
 */
@Composable
fun Modifier.ailaLiquidGlassBarOptics(
    shape: Shape,
    cornerRadius: Dp
): Modifier {
    val dark = AppTheme.isDarkMode
    val accent = AppTheme.PrimaryBlue
    val insetShape = RoundedCornerShape((cornerRadius - 1.25.dp).coerceAtLeast(0.dp))

    val outerRim = if (dark) {
        Brush.verticalGradient(
            0f to Color(0x9EFFFFFF),
            0.18f to Color(0x38FFFFFF),
            0.55f to Color(0x14FFFFFF),
            0.85f to Color(0x2BFFFFFF),
            1f to Color(0x66FFFFFF)
        )
    } else {
        Brush.verticalGradient(
            0f to Color(0xEBFFFFFF),
            0.22f to Color(0x99FFFFFF),
            0.55f to Color(0x3D0F172A),
            0.86f to Color(0x47FFFFFF),
            1f to Color(0xCCFFFFFF)
        )
    }

    val innerBevel = if (dark) {
        Brush.linearGradient(
            0f to Color(0x4DFFFFFF),
            0.28f to Color(0x0DFFFFFF),
            0.72f to Color(0x08FFFFFF),
            1f to Color(0x38FFFFFF),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    } else {
        Brush.linearGradient(
            0f to Color(0x99FFFFFF),
            0.30f to Color(0x1FFFFFFF),
            0.70f to Color(0x120F172A),
            1f to Color(0x6BFFFFFF),
            start = Offset.Zero,
            end = Offset.Infinite
        )
    }

    return this
        .clip(shape)
        .drawWithCache {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@drawWithCache onDrawBehind {}

            // Convex vertical dome shading simulating overhead light through a curved glass pill.
            val dome = if (dark) {
                Brush.verticalGradient(
                    0f to Color(0x30FFFFFF),
                    0.16f to Color(0x12FFFFFF),
                    0.46f to Color(0x04FFFFFF),
                    0.78f to Color(0x14000000),
                    0.93f to Color(0x14FFFFFF),
                    1f to Color(0x28FFFFFF),
                    startY = 0f,
                    endY = h
                )
            } else {
                Brush.verticalGradient(
                    0f to Color(0x6BFFFFFF),
                    0.18f to Color(0x2EFFFFFF),
                    0.50f to Color(0x0AFFFFFF),
                    0.80f to Color(0x121B2E7A),
                    0.94f to Color(0x2EFFFFFF),
                    1f to Color(0x57FFFFFF),
                    startY = 0f,
                    endY = h
                )
            }

            // Crisp meniscus glint right along the curved top crest.
            val crestHeight = (h * 0.30f).coerceAtLeast(1f)
            val topCrest = Brush.verticalGradient(
                0f to Color(if (dark) 0x26FFFFFF else 0x52FFFFFF),
                1f to Color.Transparent,
                startY = 0f,
                endY = crestHeight
            )

            // Delicate specular cap reflections on the left/right rounded shoulders (gives 3D thickness).
            val shoulderRadius = minOf(w, h) * 0.85f
            val topLeftGlow = Brush.radialGradient(
                colors = listOf(Color(if (dark) 0x22FFFFFF else 0x42FFFFFF), Color.Transparent),
                center = Offset(shoulderRadius * 0.35f, h * 0.14f),
                radius = shoulderRadius
            )
            val bottomRightGlow = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = if (dark) 0.13f else 0.09f), Color.Transparent),
                center = Offset(w - shoulderRadius * 0.32f, h * 0.90f),
                radius = shoulderRadius * 0.95f
            )

            // Subtle lower internal caustic line for real thick-glass feel.
            val bottomLipStart = h * 0.78f
            val bottomCaustic = Brush.verticalGradient(
                0f to Color.Transparent,
                0.72f to Color(if (dark) 0x16FFFFFF else 0x2AFFFFFF),
                1f to Color(if (dark) 0x05FFFFFF else 0x0AFFFFFF),
                startY = bottomLipStart,
                endY = h
            )

            onDrawBehind {
                drawRect(dome)
                drawRect(topCrest, size = size.copy(height = crestHeight))
                drawCircle(topLeftGlow, radius = shoulderRadius, center = Offset(shoulderRadius * 0.35f, h * 0.14f))
                drawCircle(bottomRightGlow, radius = shoulderRadius * 0.95f, center = Offset(w - shoulderRadius * 0.32f, h * 0.90f))
                drawRect(bottomCaustic, topLeft = Offset(0f, bottomLipStart), size = size.copy(height = h - bottomLipStart))
            }
        }
        .border(if (dark) 0.9.dp else 1.dp, outerRim, shape)
        .padding(1.25.dp)
        .border(0.8.dp, innerBevel, insetShape)
}

/**
 * Raised 3D liquid droplet surface for the active sliding tab lens in Liquid Glass (App only).
 * Scales subtly upward as [lift] increases during drags and tab transitions.
 */
@Composable
fun BoxScope.AilaLiquidGlassLens(
    lift: () -> Float,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(percent = 50)
    if (AppTheme.liteEffects) {
        Box(
            modifier = modifier.ailaGlassSurface(
                shape = shape,
                tint = if (AppTheme.isDarkMode) Color(0x1FFFFFFF) else Color(0x59FFFFFF)
            )
        )
        return
    }

    val dark = AppTheme.isDarkMode
    val reduceMotion = AppTheme.reduceMotion

    val outerRim = if (dark) {
        Brush.verticalGradient(
            0f to Color(0xB8FFFFFF),
            0.28f to Color(0x38FFFFFF),
            0.72f to Color(0x18FFFFFF),
            1f to Color(0x6EFFFFFF)
        )
    } else {
        Brush.verticalGradient(
            0f to Color(0xFFFFFFFF),
            0.35f to Color(0xA6FFFFFF),
            0.72f to Color(0x280F172A),
            1f to Color(0xE0FFFFFF)
        )
    }

    val innerRim = Brush.linearGradient(
        0f to Color(if (dark) 0x55FFFFFF else 0xA8FFFFFF),
        0.38f to Color.Transparent,
        0.72f to Color.Transparent,
        1f to Color(if (dark) 0x3DFFFFFF else 0x7AFFFFFF),
        start = Offset.Zero,
        end = Offset.Infinite
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                val l = if (reduceMotion) 0f else lift().coerceIn(0f, 1f)
                scaleX = 1f + 0.025f * l
                scaleY = 1f + 0.09f * l
                val baseElev = if (dark) 6.dp else 5.dp
                val extraElev = 7.dp * l
                shadowElevation = (baseElev + extraElev).toPx()
                this.shape = shape
                clip = false
                ambientShadowColor = if (dark) Color(0x88000000) else Color(0x291B2E7A)
                spotShadowColor = if (dark) Color(0xA8000000) else Color(0x381B2E7A)
            }
            .clip(shape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@drawWithCache onDrawBehind {}

                val body = if (dark) {
                    Brush.verticalGradient(
                        0f to Color(0x4AFFFFFF),
                        0.22f to Color(0x28FFFFFF),
                        0.56f to Color(0x14FFFFFF),
                        0.84f to Color(0x1F000000),
                        1f to Color(0x2EFFFFFF),
                        startY = 0f,
                        endY = h
                    )
                } else {
                    Brush.verticalGradient(
                        0f to Color(0xD9FFFFFF),
                        0.26f to Color(0x9CFFFFFF),
                        0.58f to Color(0x69FFFFFF),
                        0.86f to Color(0x52E2E8F5),
                        1f to Color(0xBAFFFFFF),
                        startY = 0f,
                        endY = h
                    )
                }

                val glintHeight = (h * 0.36f).coerceAtLeast(1f)
                val glint = Brush.verticalGradient(
                    0f to Color(if (dark) 0x38FFFFFF else 0x6EFFFFFF),
                    1f to Color.Transparent,
                    startY = 0f,
                    endY = glintHeight
                )

                val centerSheen = Brush.radialGradient(
                    colors = listOf(
                        Color(if (dark) 0x20FFFFFF else 0x45FFFFFF),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.32f, h * 0.16f),
                    radius = maxOf(w, h) * 0.72f
                )

                onDrawBehind {
                    drawRect(body)
                    drawRect(glint, size = size.copy(height = glintHeight))
                    drawCircle(centerSheen, radius = maxOf(w, h) * 0.72f, center = Offset(w * 0.32f, h * 0.16f))
                }
            }
            .border(0.9.dp, outerRim, shape)
            .padding(1.1.dp)
            .border(0.65.dp, innerRim, shape)
    )
}
