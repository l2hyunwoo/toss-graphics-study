#version 320 es

// Per-vertex inputs. The location numbers match glVertexAttribPointer in Shapes.kt.
layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec3 aColor;

// Same value for every vertex in one draw call. Keeps the circle round on a non-square screen.
uniform vec2 uScale;

// Output to the fragment shader. The rasterizer interpolates it across the triangle.
out vec3 vColor;

void main() {
    vColor = aColor;
    // gl_Position is in clip space. With w = 1.0 it is the same as NDC (-1..1 on each axis).
    gl_Position = vec4(aPosition * uScale, 0.0, 1.0);
}
