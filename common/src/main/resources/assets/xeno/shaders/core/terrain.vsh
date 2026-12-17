#version 460
/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 3 as
 * published by the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Additional Permission under GNU GPL version 3 section 7:
 * This program is subject to The Linking Exception; see the LICENSE
 * file in the root of this repository for the full exception terms.
 */
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>
#include <minecraft:terrainglobals.glsl>
#ifndef MULTIDRAW_TERRAIN
    #include <minecraft:chunksection.glsl>
#endif

#ifdef XENO_DRAWID_MULTIDRAW
uniform usamplerBuffer ChunkSectionBuffer;
layout(push_constant) uniform XenoDrawPushConstants {
    ivec4 XenoDrawInfo;
};
#elif defined(MULTIDRAW_TERRAIN)
layout(location = 0) in ivec3 ChunkPosition;
layout(location = 1) in float ChunkVisibility;
layout(location = 2) in ivec2 BufferStartOffsets;
#endif

#ifndef OIT_ALPHA_ONLY
uniform sampler2D Sampler2;
#endif

uniform usamplerBuffer TerrainVertexBuffer;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 4) out float chunkVisibility;

vec3 unpackPosition(uint packed) {
    ivec3 q = ivec3(packed & 0xFFu, (packed >> 8u) & 0xFFu, (packed >> 16u) & 0xFFu) - 7;
    ivec3 whole = q / 15;
    ivec3 rem = q - whole * 15;
    precise vec3 res = vec3(whole) + vec3(rem) / 15.0f;
    return res;
}

struct VertexData {
    vec3 position;
    vec4 color;
    vec2 UV0;
    vec2 UV2;
};

VertexData decodeVertex(usamplerBuffer vertexBuffer, ivec2 vertexBufferOffsets, int vertexID) {
    int faceID = vertexID >> 2;
    int cornerID = vertexID & 3;

    uvec4 packedFace = texelFetch(vertexBuffer, vertexBufferOffsets.x + faceID * PER_FACE_INCREMENT);

    int bakedQuadIndex = int(packedFace.y >> 16u);
    vec3 baseColor = vec3(
        float(packedFace.x >> 24u),
        float(packedFace.y & 0xFFu),
        float((packedFace.y >> 8u) & 0xFFu)
    ) * (1.0f / 255.0f);

    uint lightBrightWord = ((cornerID >> 1) == 1) ? packedFace.w : packedFace.z;
    uint cornerLB = (lightBrightWord >> (16u * (uint(cornerID) & 1u))) & 0xFFFFu;
    float brightness = float(cornerLB & 0x3Fu) * (1.0f / 60.0f);

    #ifndef OIT_ALPHA_ONLY
    vec2 UV2 = vec2(float((cornerLB >> 6u) & 0x1Fu), float(cornerLB >> 11u)) * (8.0f / 255.0f);
    #else
    vec2 UV2 = vec2(0.0f);
    #endif

    int bakedQuadBufferIndex = vertexBufferOffsets.y + (bakedQuadIndex * PER_BAKED_FACE_INCREMENT) + cornerID * PER_BAKED_FACE_VERTEX_INCREMENT;
    uvec4 baked = texelFetch(vertexBuffer, bakedQuadBufferIndex);
    vec3 bakedPos = vec3(
        float(baked.x & 0x1FFFFFu),
        float(baked.y & 0x1FFFFFu),
        float(((baked.x >> 21u) & 0x7FFu) | ((baked.y >> 21u) << 11u))
    ) * (1.0f / 65536.0f) - 8.0f;

    precise vec3 position = unpackPosition(packedFace.x) + bakedPos;
    #ifdef XENO_EXTENDED_TERRAIN_VERTEX_COLORS
    uint extC = texelFetch(vertexBuffer, bakedQuadBufferIndex + 1).x;
    vec4 extColor = vec4(
        float(extC & 0xFFu),
        float((extC >> 8u) & 0xFFu),
        float((extC >> 16u) & 0xFFu),
        float(extC >> 24u)
    ) * (1.0f / 255.0f);
    vec4 color = vec4(baseColor * brightness, 1.0f) * extColor;
    #else
    vec4 color = vec4(baseColor * brightness, 1.0f);
    #endif
    vec2 UV0 = uintBitsToFloat(baked.zw);

    return VertexData(position, color, UV0, UV2);
}

invariant gl_Position;

void main() {
#ifdef XENO_DRAWID_MULTIDRAW
    int drawOffset = (XenoDrawInfo.x + gl_DrawID) * 2;
    uvec4 sec0 = texelFetch(ChunkSectionBuffer, drawOffset);
    uvec4 sec1 = texelFetch(ChunkSectionBuffer, drawOffset + 1);
    ivec3 ChunkPosition = ivec3(int(sec0.x), int(sec0.y), int(sec0.z));
    float ChunkVisibility = uintBitsToFloat(sec0.w);
    ivec2 BufferStartOffsets = ivec2(int(sec1.x), int(sec1.y));
#endif
    VertexData vertexData = decodeVertex(TerrainVertexBuffer, BufferStartOffsets, gl_VertexIndex);

    precise vec3 pos = vertexData.position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    #ifndef OIT_ALPHA_ONLY
    vertexColor = vertexData.color * sample_lightmap(Sampler2, vertexData.UV2);
    #else
    vertexColor = vertexData.color;
    #endif
    texCoord0 = vertexData.UV0;

    float dist = length(pos);
    chunkVisibility = mix(1.0f, ChunkVisibility, clamp((dist - 16.0f) * 0.0625f, 0.0f, 1.0f));
}
