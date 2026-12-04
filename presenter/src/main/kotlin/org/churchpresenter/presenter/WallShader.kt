package org.churchpresenter.presenter

import org.jetbrains.skia.RuntimeEffect

/** The most tiles one pass can draw: the shader's uniform arrays are this long. */
internal const val WALL_MAX_TILES = 16

/** Mesh nodes a tile may carry: the most a 5 x 5 grid holds. */
internal const val WALL_MESH_NODES = 25

/** Polygon corners a mask may carry; matches [org.churchpresenter.settings.MASK_MAX_POINTS]. */
internal const val WALL_MASK_POINTS = 8

/**
 * The one shader every corrected wall is drawn with. For each pixel of the output surface it finds the
 * tile the pixel belongs to, finds the spot of the tile's picture that shows there (undoing the
 * keystone, the mesh and the turn), samples the picture, fades it across the overlaps, matches its
 * colour, and cuts the mask -- in that order, in one pass.
 *
 * `content` is the whole picture, laid out at the surface's pixel scale from its top left corner. A
 * pixel outside every tile is a hole in the wall and draws black.
 */
internal const val WALL_SKSL = """
uniform shader content;
uniform shader lut;
uniform int count;
uniform float lutSize;
uniform float4 dst[16];
uniform float4 src[16];
uniform float3 hx[16];
uniform float3 hy[16];
uniform float3 hz[16];
uniform float4 meshInfo[16];
uniform float2 meshNodes[400];
uniform float4 edgePx[16];
uniform float4 edgeH[16];
uniform float4 edgeV[16];
uniform float4 colA[16];
uniform float4 colB[16];
uniform float4 maskInfo[16];
uniform float2 maskPts[128];

float ramp(float t, float curve) {
    t = clamp(t, 0.0, 1.0);
    if (curve < 0.5) return t;
    if (curve < 1.5) return t * t * (3.0 - 2.0 * t);
    return (1.0 - cos(3.14159265 * t)) * 0.5;
}

float edgeWeight(float d, float overlap, float4 e) {
    if (overlap <= 0.5) return 1.0;
    float t = d / overlap;
    if (t >= 1.0) return 1.0;
    return pow(ramp(t, e.x), 1.0 / max(e.y, 0.1));
}

half4 lutLookup(half4 c) {
    float n = lutSize;
    float3 v = clamp(c.rgb, 0.0, 1.0) * (n - 1.0);
    float bz = floor(v.z);
    float bz1 = min(bz + 1.0, n - 1.0);
    float tz = v.z - bz;
    float2 xy = v.xy + 0.5;
    float3 s0 = lut.eval(float2(bz * n + xy.x, xy.y)).rgb;
    float3 s1 = lut.eval(float2(bz1 * n + xy.x, xy.y)).rgb;
    return half4(half3(mix(s0, s1, tz)), c.a);
}

half4 main(float2 p) {
    for (int i = 0; i < 16; i++) {
        if (i >= count) break;
        float4 d = dst[i];
        if (p.x < d.x || p.y < d.y || p.x >= d.x + d.z || p.y >= d.y + d.w) continue;
        if (meshInfo[i].w > 0.5) return half4(0.0, 0.0, 0.0, 1.0);
        float2 u = (p - d.xy) / d.zw;
        float2 m = u;
        if (meshInfo[i].z > 0.5) {
            float cols = meshInfo[i].x;
            float rows = meshInfo[i].y;
            float fx = clamp(u.x, 0.0, 1.0) * (cols - 1.0);
            float fy = clamp(u.y, 0.0, 1.0) * (rows - 1.0);
            float cx = min(floor(fx), cols - 2.0);
            float cy = min(floor(fy), rows - 2.0);
            float tx = fx - cx;
            float ty = fy - cy;
            for (int row = 0; row < 4; row++) {
                for (int col = 0; col < 4; col++) {
                    if (float(row) == cy && float(col) == cx) {
                        float2 na = meshNodes[i * 25 + row * 5 + col];
                        float2 nb = meshNodes[i * 25 + row * 5 + col + 1];
                        float2 nc = meshNodes[i * 25 + row * 5 + col + 5];
                        float2 nd = meshNodes[i * 25 + row * 5 + col + 6];
                        m = mix(mix(na, nb, tx), mix(nc, nd, tx), ty);
                    }
                }
            }
        }
        float3 q = float3(m, 1.0);
        float w = dot(hz[i], q);
        float2 uv = float2(dot(hx[i], q), dot(hy[i], q)) / (abs(w) < 0.000001 ? 1.0 : w);
        float2 sp = src[i].xy + uv * src[i].zw;
        half4 c = content.eval(sp);
        float2 local = p - d.xy;
        float2 far = d.zw - local;
        float weight = edgeWeight(local.x, edgePx[i].x, edgeH[i])
            * edgeWeight(far.x, edgePx[i].y, edgeH[i])
            * edgeWeight(local.y, edgePx[i].z, edgeV[i])
            * edgeWeight(far.y, edgePx[i].w, edgeV[i]);
        if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) c = half4(0.0, 0.0, 0.0, 1.0);
        float3 rgb = c.a > 0.0001 ? float3(c.rgb) / float(c.a) : float3(0.0);
        float blk = colB[i].w;
        rgb = max(rgb - blk, 0.0) / max(1.0 - blk, 0.0001);
        rgb *= colB[i].xyz;
        rgb += colA[i].x;
        rgb = (rgb - 0.5) * colA[i].y + 0.5;
        float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
        rgb = mix(float3(luma), rgb, colA[i].z);
        rgb = pow(max(rgb, 0.0), float3(1.0 / max(colA[i].w, 0.1)));
        half4 outC = half4(half3(rgb * float(c.a)), c.a);
        if (maskInfo[i].w > 0.5) outC = lutLookup(half4(half3(rgb), c.a)) * c.a;
        float cover = 1.0;
        float mn = maskInfo[i].x;
        if (mn >= 3.0) {
            bool inside = false;
            float nearest = 1.0e9;
            float2 mp = u * d.zw;
            for (int k = 0; k < 8; k++) {
                if (float(k) >= mn) break;
                float2 ma = maskPts[i * 8 + k] * d.zw;
                float2 mb = maskPts[i * 8] * d.zw;
                if (float(k) + 1.0 < mn) mb = maskPts[i * 8 + k + 1] * d.zw;
                if (((ma.y > mp.y) != (mb.y > mp.y)) && (mp.x < (mb.x - ma.x) * (mp.y - ma.y) / (mb.y - ma.y) + ma.x)) {
                    inside = !inside;
                }
                float2 ab = mb - ma;
                float len2 = max(dot(ab, ab), 0.0001);
                float sg = clamp(dot(mp - ma, ab) / len2, 0.0, 1.0);
                nearest = min(nearest, length(mp - (ma + ab * sg)));
            }
            float feather = max(maskInfo[i].y, 0.0);
            float edge = inside ? 1.0 : 0.0;
            if (feather > 0.5) edge = clamp(0.5 + (inside ? nearest : -nearest) / feather, 0.0, 1.0);
            cover = maskInfo[i].z > 0.5 ? 1.0 - edge : edge;
        }
        float lift = max(edgeH[i].z, edgeV[i].z);
        outC = outC * half(weight * cover) + half4(half3(lift * (1.0 - weight)), 0.0) * c.a;
        return outC;
    }
    return half4(0.0, 0.0, 0.0, 1.0);
}
"""

/** The compiled shader, or null when this machine's Skia refused it -- then the wall draws uncorrected. */
internal val wallEffect: RuntimeEffect? by lazy {
    runCatching { RuntimeEffect.makeForShader(WALL_SKSL) }.getOrNull()
}
