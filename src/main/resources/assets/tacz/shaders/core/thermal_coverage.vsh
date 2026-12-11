#version 330
#extension GL_ARB_separate_shader_objects : require

// 热成像覆盖重放的顶点着色器（只配 thermal_coverage.fsh 使用）。
// 位置与 UV 的计算与原版 entity.vsh 完全相同；片元只需要 texCoord0（location 6）。
//
// THERMAL_DEPTH_NUDGE（只在光影包下的重放管线里定义，2026-12）：
// 场景深度由光影包的实体程序写入，和这里原版矩阵算出的深度之间有一个近似【固定的绝对误差】
// （不同矩阵链 / 深度范围换算的浮点舍入，量级 1e-7）。D32F 的硬件 depth bias「常量单位」按深度值的
// 指数【相对】计算，反向 Z 下远处深度值很小，几个单位盖不住这个误差 —— 正对镜头的面
// （坡度≈0，坡度偏移也帮不上）整片在深度测试里输掉：鸡的正面、史莱姆整只不显示（玩家截图 2026-12-12）。
// 这里直接把窗口深度朝相机方向加一个固定量：clip.z += K * clip.w 只改深度、不改屏幕 xy 覆盖，
// 与深度格式、驱动对 bias 单位的实现、GL/Vulkan 后端都无关。26.3 是反向深度（近处深度更大），
// 正值 = 朝向相机。K = 1e-6 ≈ 估计误差的 3–10 倍；换算成穿墙容差约 dist² × K / 0.05 格：
// 50 格处 5 cm、100 格处 20 cm —— 远小于一格墙的厚度。斜面上的亚像素抖动另由管线的坡度偏移处理。

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 2) in vec2 UV0;

layout(location = 6) out vec2 texCoord0;

// THERMAL_FACE_SHIFT（只对史莱姆、鸡，2026-12，移植自 26.2 线 MATCH_SHIFTED_FACE 的思路）：
// Complementary Reimagined 的 FLICKERING_FIX 对 entityId 50084（Slime, Chicken）执行
//     gl_Position.z -= 0.0001 + 0.00005 * pow2(TAA_JITTER);   // TAA 默认开、TAA_JITTER 默认 1 → 0.00015
// 这是光影自己的正向 Z 裁剪空间（Iris DepthTransformer 先 iris_undoRevZ），Iris 随后换回反向 Z：
// Vulkan（zZeroToOne）z' = 0.5 * (w - z)，GL z' = -z。两种后端的净效果相同：窗口深度朝相机方向多了
// 0.5 * s / w。这里在原版（反向 Z）裁剪空间里加回同样的量：zZeroToOne 加 0.5 * s，否则加 s。
// 偏移是常量、不乘 w，2 格处约 4e-5 的窗口深度，远大于上面的固定微调，所以只靠微调救不回这两种实体的正面。
// s 取 0.0003（覆盖 TAA_JITTER 0–2），只用于这两种实体，配合 ≥ 场景深度的普通测试：
// 偏移 = 朝相机，约等于放宽 0.3% 的距离（2 格 6 mm、100 格 30 cm），远小于一格墙。

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#ifdef THERMAL_DEPTH_NUDGE
    gl_Position.z += 1.0e-6 * gl_Position.w;
#endif
#ifdef THERMAL_FACE_SHIFT
#ifdef THERMAL_Z_ZERO_TO_ONE
    gl_Position.z += 0.5 * 0.0003;
#else
    gl_Position.z += 0.0003;
#endif
#endif
    texCoord0 = UV0;
}
