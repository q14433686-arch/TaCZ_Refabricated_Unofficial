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

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#ifdef THERMAL_DEPTH_NUDGE
    gl_Position.z += 1.0e-6 * gl_Position.w;
#endif
    texCoord0 = UV0;
}
