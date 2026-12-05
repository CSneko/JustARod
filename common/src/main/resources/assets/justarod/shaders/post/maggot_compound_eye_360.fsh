#version 330

uniform sampler2D InSampler;
uniform sampler2D LeftSampler;
uniform sampler2D RightSampler;
uniform sampler2D BackSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 LeftSize;
    vec2 RightSize;
    vec2 BackSize;
};

layout(std140) uniform PanoramaConfig {
    float CellDensity;
    float SeptaStrength;
};

out vec4 fragColor;

const float PI = 3.14159265359;
const float HALF_PI = 1.57079632679;
const float QUARTER_PI = 0.78539816339;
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

// 真·360° 柱面等距全景采样：将方位角 theta ∈ [-PI, +PI] 无缝映射到 前 / 右 / 左 / 后 四张 90° 水平视场画面
vec3 sample360(float theta, float yNorm) {
    // 归一化到 [-PI, PI]
    if (theta > PI) theta -= 2.0 * PI;
    if (theta < -PI) theta += 2.0 * PI;

    float absT = abs(theta);
    float localT;
    vec2 uv;
    if (absT <= QUARTER_PI) {
        // 正前 (-45° .. +45°)
        localT = theta;
        uv.x = 0.5 + 0.5 * tan(localT);
        uv.y = 0.5 + yNorm / max(0.35, cos(localT));
        return texture(InSampler, clamp(uv, vec2(0.002), vec2(0.998))).rgb;
    } else if (theta > QUARTER_PI && theta <= 3.0 * QUARTER_PI) {
        // 正右 (+45° .. +135°)，中心在 +90°
        localT = theta - HALF_PI;
        uv.x = 0.5 + 0.5 * tan(localT);
        uv.y = 0.5 + yNorm / max(0.35, cos(localT));
        return texture(RightSampler, clamp(uv, vec2(0.002), vec2(0.998))).rgb;
    } else if (theta < -QUARTER_PI && theta >= -3.0 * QUARTER_PI) {
        // 正左 (-135° .. -45°)，中心在 -90°
        localT = theta + HALF_PI;
        uv.x = 0.5 + 0.5 * tan(localT);
        uv.y = 0.5 + yNorm / max(0.35, cos(localT));
        return texture(LeftSampler, clamp(uv, vec2(0.002), vec2(0.998))).rgb;
    } else {
        // 正后 (+135° .. +180° 或 -180° .. -135°)，中心在 ±180°
        localT = (theta > 0.0) ? (theta - PI) : (theta + PI);
        uv.x = 0.5 + 0.5 * tan(localT);
        uv.y = 0.5 + yNorm / max(0.35, cos(localT));
        return texture(BackSampler, clamp(uv, vec2(0.002), vec2(0.998))).rgb;
    }
}

void main() {
    float aspect = OutSize.x / max(1.0, OutSize.y);
    // X: [-180° .. +180°] 整圈 360° 无缝展开！（中心=正前 0°，左四分之一=正左 -90°，右四分之一=正右 +90°，最左/最右=正后 ±180°）
    float theta = (texCoord.x - 0.5) * 2.0 * PI;
    // 垂直缩放 0.74 让上下视野比例自然不压缩、不裁顶
    float yNorm = (texCoord.y - 0.5) * 0.74;

    vec3 col = sample360(theta, yNorm);

    // 清晰透亮的昆虫光谱
    vec3 scotopic = pow(max(col, vec3(0.0)), vec3(0.86));
    float luma = dot(scotopic, vec3(0.2126, 0.7152, 0.0722));
    vec3 insect;
    insect.r = scotopic.r * 0.86 + scotopic.b * 0.09 + scotopic.g * 0.05;
    insect.g = scotopic.g * 0.99 + scotopic.b * 0.07;
    insect.b = scotopic.b * 1.08 + scotopic.g * 0.09 + scotopic.r * 0.02;
    insect = mix(vec3(luma), insect, 1.10);

    // 柔和精致的蜂窝复眼微晶格（前后左右连贯包裹整幅 360° 全景，完全不糊眼睛）
    vec2 aspectPos = vec2((texCoord.x - 0.5) * aspect, texCoord.y - 0.5);
    vec4 h = hexGrid(aspectPos * CellDensity);
    float edgeD = hexEdgeDist(h.xy);
    float septa = smoothstep(0.435, 0.495, edgeD);
    // 屏幕左右背后区域网纹略清晰一点，帮助大脑一眼区分“前方视野”和“背后视野”！
    float rearFactor = smoothstep(0.22, 0.48, abs(texCoord.x - 0.5));
    float septaAlpha = mix(0.08, SeptaStrength, rearFactor);
    insect *= 1.0 - septa * septaAlpha;

    // 背后区域叠加一丝极淡的冷青紫视觉区分，一眼分辨正前 vs 身后！
    insect = mix(insect, insect * vec3(0.90, 0.98, 1.08), rearFactor * 0.45);

    // 上下极淡的球面微暗角
    float vEdge = smoothstep(0.36, 0.50, abs(texCoord.y - 0.5));
    insect *= 1.0 - vEdge * 0.30;

    fragColor = vec4(clamp(insect, 0.0, 1.0), 1.0);
}
