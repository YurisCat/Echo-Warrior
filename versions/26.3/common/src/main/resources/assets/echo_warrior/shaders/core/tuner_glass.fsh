#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;
layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 pixel = texCoord0 * vec2(416.0, 232.0) - vec2(8.0, 10.0);
    vec2 uv = pixel / vec2(401.0, 190.0);
    float strength = vertexColor.a * texture(Sampler0, texCoord0).a;

    // Lock the dark inter-row gap to the artwork. Fade it out below two device pixels per row.
    float resolved = 1.0 - smoothstep(0.50, 0.88, fwidth(pixel.y));
    float gap = resolved * smoothstep(0.55, 0.96, fract(pixel.y));
    vec2 d = uv * 2.0 - 1.0;
    float edge = dot(d * d, d * d) * 0.5;

    float reflection = 1.0 - smoothstep(0.0, 0.70, uv.x + uv.y * 0.78);
    float attenuation = 0.012 + 0.17 * gap + 0.13 * edge;
    vec3 emission = vec3(0.10, 1.0, 0.36) * (0.022 * (1.0 - edge))
                  + vec3(0.029, 0.048, 0.044) * reflection * reflection;
    // Add light and attenuate the existing UI in a single blend, without resampling any glyphs.
    fragColor = vec4(emission * (1.0 - 0.30 * gap), attenuation) * strength;
}
