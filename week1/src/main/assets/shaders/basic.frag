#version 320 es

// Fragment shaders have no default float precision in GLSL ES. You must declare one.
precision mediump float;

// Interpolated value from the vertex shader. The name and type must match the "out" variable.
in vec3 vColor;

// The color written to the framebuffer (color attachment 0).
out vec4 fragColor;

void main() {
    fragColor = vec4(vColor, 1.0);
}
