#version 330

uniform sampler2D InSampler;
uniform sampler2D RearLeftSampler;
uniform sampler2D RearRightSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 RearLeftSize;
    vec2 RearRightSize;
};

layout(std140) uniform CompoundEyeConfig {
    float CellDensity;
    float RearHexDensity;
    float Curvature;
    float RearActive;
};

out vec4 fragColor;

const vec2 HEX_S = vec2(1.0, 1.7320508);
const vec2 HEX_HALF = vec2(0.5, 0.8660254);

vec4 hexGrid(vec2 p) {
    vec2 a = mod(p, HEX_S) - HEX_HALF;
    vec2 b = mod(p - HEX_HALF, HEX_S) - HEX_HALF;
    vec2 gv = dot(a, a) < dot(b, b) ? a : b;
    return vec4(gv, p - gv);
}

float hexEdgeDist(vec2 gv) {
    vec2 a = abs(gv);
    float d = dot(a, normalize(HEX_S));
    return max(d, a.x);
}

// 昆虫双翅目光谱重构（清晰透亮、高蓝绿/青紫敏锐、暗部柔和提亮）
vec3 insectSpectrum(vec3 color, float tintStrength) {
    vec3 scotopic = pow(max(color, vec3(0.0)), vec3(0.87));
    float luma = dot(scotopic, vec3(0.2126, 0.7152, 0.0722));
    vec3 shifted;
    shifted.r = scotopic.r * 0.88 + scotopic.b * 0.08 + scotopic.g * 0.04;
    shifted.g = scotopic.g * 0.99 + scotopic.b * 0.06;
    shifted.b = scotopic.b * 1.07 + scotopic.g * 0.08 + scotopic.r * 0.02;
    float darkLift = (1.0 - smoothstep(0.04, 0.42, luma)) * 0.09;
    shifted += vec3(0.04, 0.08, 0.10) * darkLift;
    return mix(color, mix(vec3(luma), shifted, 1.08), tintStrength);
}

// 绘制一枚位于左上/右上的“真实后视六边形蜂窝副眼”
// mirrorX = true 让后视画面像汽车后视镜一样左右符合直觉！
vec4 renderRearOmmatidium(sampler2D rearTex, vec2 aspectUV, vec2 centerAspect, vec2 radiusAspect, bool mirrorX) {
    vec2 rel = (aspectUV - centerAspect) / radiusAspect; // 归一化局部坐标 [-1, 1]
    // 外轮廓做成六边形昆虫复眼瓣（而非呆板矩形）
    float outerHex = hexEdgeDist(rel * 0.5);
    float borderOuter = 0.50;
    float borderInner = 0.455;
    if (outerHex > borderOuter + 0.015) {
        return vec4(0.0);
    }

    // 柔和的凸球面鱼眼采样（后视镜内有真实复眼隆起曲率）
    float r2 = dot(rel, rel);
    vec2 warped = rel * (0.86 + 0.14 * r2);
    vec2 uv = warped * 0.5 + 0.5;
    if (mirrorX) {
        uv.x = 1.0 - uv.x;
    }
    uv = clamp(uv, vec2(0.005), vec2(0.995));

    // 副眼内部带清晰可见的蜂窝小眼微透镜（一眼认出是苍蝇侧后方副眼！）
    vec4 h = hexGrid(rel * (RearHexDensity * 0.32));
    vec2 gv = h.xy;
    float edgeD = hexEdgeDist(gv);
    vec2 cellUV = clamp((h.zw / (RearHexDensity * 0.32)) * (0.86 + 0.14 * r2) * 0.5 + 0.5, vec2(0.005), vec2(0.995));
    if (mirrorX) {
        cellUV.x = 1.0 - cellUV.x;
    }

    vec2 lensUV = clamp(uv - gv * 0.006, vec2(0.005), vec2(0.995));
    vec3 raw = texture(rearTex, lensUV).rgb;
    vec3 cellAvg = texture(rearTex, cellUV).rgb;
    vec3 col = mix(raw, cellAvg, 0.16);
    col = insectSpectrum(col, 0.85);

    // 副眼内部六边形色素微网 + 湿润角膜光泽
    float septa = smoothstep(0.41, 0.495, edgeD);
    float spec = pow(max(0.0, 1.0 - length(gv - vec2(-0.14, 0.16)) * 3.5), 3.0) * 0.10;
    col = (col + vec3(0.68, 0.90, 1.0) * spec) * (1.0 - septa * 0.28);

    // 外圈深色角质膜 + 淡青/粉白生物光边
    float rimGlow = smoothstep(borderInner - 0.025, borderInner, outerHex) * (1.0 - smoothstep(borderInner, borderOuter, outerHex));
    float darkRim = smoothstep(borderInner, borderOuter, outerHex);
    col = mix(col, vec3(0.10, 0.18, 0.22), darkRim * 0.82);
    col += vec3(0.45, 0.82, 0.90) * rimGlow * 0.35;

    float alpha = 1.0 - smoothstep(borderOuter - 0.012, borderOuter + 0.012, outerHex);
    return vec4(col, alpha * 0.94);
}

void main() {
    float aspect = OutSize.x / max(1.0, OutSize.y);
    vec2 centered = texCoord - 0.5;
    vec2 aspectPos = vec2(centered.x * aspect, centered.y);
    float radial = length(aspectPos);
    float r2 = dot(aspectPos, aspectPos);

    // 1. 主视野：中央 100% 锐利清晰，仅在四周边缘保留极克制的宽视野蜂窝角膜质感
    vec2 domeUV = clamp(0.5 + centered * (1.0 + Curvature * r2), vec2(0.001), vec2(0.999));
    vec3 frontCol = texture(InSampler, domeUV).rgb;
    frontCol = insectSpectrum(frontCol, 0.65);

    // 外围淡淡的蜂窝晶格（中央完全不挡视线，边缘自然过渡出昆虫眼廓）
    float edgeMask = smoothstep(0.42, 0.98, radial);
    if (edgeMask > 0.005) {
        vec4 h = hexGrid(aspectPos * CellDensity);
        float edgeD = hexEdgeDist(h.xy);
        float septa = smoothstep(0.43, 0.495, edgeD);
        frontCol *= 1.0 - septa * edgeMask * 0.32;
    }

    // 极柔和的外缘球面微暗角
    frontCol *= 1.0 - smoothstep(0.72, 1.28, radial) * 0.28;

    // 2. 左上 & 右上：两簇真实实时渲染的「后视六边形蜂窝副眼」（直接看见左后方 -130° 与右后方 +130°！）
    vec3 finalRgb = frontCol;
    if (RearActive > 0.5) {
        float padX = aspect * 0.5 - 0.245;
        float posY = 0.295; // GLSL texCoord.y=1 是屏幕顶部，centered.y=+0.295 位于屏幕上方左右角
        vec2 radius = vec2(0.205, 0.175);

        vec4 leftEye = renderRearOmmatidium(RearLeftSampler, aspectPos, vec2(-padX, posY), radius, true);
        vec4 rightEye = renderRearOmmatidium(RearRightSampler, aspectPos, vec2(padX, posY), radius, true);

        finalRgb = mix(finalRgb, leftEye.rgb, leftEye.a);
        finalRgb = mix(finalRgb, rightEye.rgb, rightEye.a);
    }

    fragColor = vec4(clamp(finalRgb, 0.0, 1.0), 1.0);
}
