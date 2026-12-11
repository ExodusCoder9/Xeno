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


#include <stdint.h>
#include <stdlib.h>
#include <string.h>

#ifdef _WIN32
  #define EXPORT __declspec(dllexport)
#else
  #define EXPORT __attribute__((visibility("default")))
#endif

#if defined(__x86_64__) || defined(_M_X64)
  #if defined(__linux__) && !defined(__ANDROID__)
    #define XENO_TARGET_CLONES __attribute__((target_clones("default", "avx2")))
    #define XENO_USE_TARGET_CLONES 1
  #else
    #define XENO_USE_TARGET_CLONES 0
  #endif
#else
  #define XENO_USE_TARGET_CLONES 0
#endif

typedef struct {
    uint32_t *keys_a;
    uint32_t *keys_b;
    int32_t  *quads_a;
    int32_t  *quads_b;
    int32_t   capacity;
} XenoSortScratch;

static _Thread_local XenoSortScratch tls_scratch = {NULL, NULL, NULL, NULL, 0};

static int ensure_scratch(XenoSortScratch *s, int32_t needed) {
    if (s->capacity >= needed) {
        return 1;
    }
    int32_t new_cap = s->capacity < 256 ? 256 : s->capacity * 2;
    while (new_cap < needed) {
        new_cap *= 2;
    }
    uint32_t *ka = (uint32_t *)realloc(s->keys_a, (size_t)new_cap * sizeof(uint32_t));
    uint32_t *kb = (uint32_t *)realloc(s->keys_b, (size_t)new_cap * sizeof(uint32_t));
    int32_t  *qa = (int32_t *)realloc(s->quads_a, (size_t)new_cap * sizeof(int32_t));
    int32_t  *qb = (int32_t *)realloc(s->quads_b, (size_t)new_cap * sizeof(int32_t));
    if (!ka || !kb || !qa || !qb) {
        if (ka) s->keys_a = ka;
        if (kb) s->keys_b = kb;
        if (qa) s->quads_a = qa;
        if (qb) s->quads_b = qb;
        return 0;
    }
    s->keys_a = ka;
    s->keys_b = kb;
    s->quads_a = qa;
    s->quads_b = qb;
    s->capacity = new_cap;
    return 1;
}

static inline uint32_t float_bits(float v) {
    uint32_t bits;
    memcpy(&bits, &v, sizeof(bits));
    return bits;
}

static inline void write_indices_short(uint16_t *restrict dst, const int32_t *restrict sorted_quads, int32_t count) {
    for (int32_t i = 0; i < count; i++) {
        uint16_t base = (uint16_t)(sorted_quads[i] * 4);
        uint16_t b0 = base;
        uint16_t b1 = (uint16_t)(base + 1);
        uint16_t b2 = (uint16_t)(base + 2);
        uint16_t b3 = (uint16_t)(base + 3);
        uint16_t *q = dst + (size_t)i * 6;
        q[0] = b0;
        q[1] = b1;
        q[2] = b2;
        q[3] = b2;
        q[4] = b3;
        q[5] = b0;
    }
}

static inline void write_indices_int(uint32_t *restrict dst, const int32_t *restrict sorted_quads, int32_t count) {
    for (int32_t i = 0; i < count; i++) {
        uint32_t base = (uint32_t)(sorted_quads[i] * 4);
        uint32_t b0 = base;
        uint32_t b1 = base + 1;
        uint32_t b2 = base + 2;
        uint32_t b3 = base + 3;
        uint32_t *q = dst + (size_t)i * 6;
        q[0] = b0;
        q[1] = b1;
        q[2] = b2;
        q[3] = b2;
        q[4] = b3;
        q[5] = b0;
    }
}

static inline void sort_small_desc(
    const float *restrict centroids,
    int32_t count,
    float cam_x,
    float cam_y,
    float cam_z,
    int32_t *restrict out_quads,
    float *restrict dist_buf
) {
    for (int32_t i = 0; i < count; i++) {
        int32_t c = i * 3;
        float dx = centroids[c] - cam_x;
        float dy = centroids[c + 1] - cam_y;
        float dz = centroids[c + 2] - cam_z;
        dist_buf[i] = dx * dx + dy * dy + dz * dz;
        out_quads[i] = i;
    }
    for (int32_t i = 1; i < count; i++) {
        int32_t q = out_quads[i];
        float d = dist_buf[q];
        int32_t j = i - 1;
        while (j >= 0 && dist_buf[out_quads[j]] < d) {
            out_quads[j + 1] = out_quads[j];
            j--;
        }
        out_quads[j + 1] = q;
    }
}

static inline void radix_pass_desc(
    const int32_t *restrict src_quads,
    const uint32_t *restrict src_keys,
    int32_t *restrict dst_quads,
    uint32_t *restrict dst_keys,
    int32_t count,
    int shift
) {
    int32_t counts[256] = {0};
    int32_t offsets[256];
    for (int32_t i = 0; i < count; i++) {
        counts[(src_keys[i] >> shift) & 0xFF]++;
    }
    int32_t sum = 0;
    for (int32_t i = 255; i >= 0; i--) {
        offsets[i] = sum;
        sum += counts[i];
    }
    for (int32_t i = 0; i < count; i++) {
        uint32_t key = src_keys[i];
        int32_t dst = offsets[(key >> shift) & 0xFF]++;
        dst_quads[dst] = src_quads[i];
        dst_keys[dst] = key;
    }
}

#define DEFINE_SORTER_BODY(FN_ATTR, FN_NAME)                                                    \
FN_ATTR static void FN_NAME(                                                                    \
    const float *restrict centroids,                                                            \
    void *restrict out_indices,                                                                 \
    int32_t quad_count,                                                                         \
    float cam_x,                                                                                \
    float cam_y,                                                                                \
    float cam_z,                                                                                \
    int32_t index_bytes                                                                         \
) {                                                                                             \
    if (quad_count <= 0) {                                                                      \
        return;                                                                                 \
    }                                                                                           \
    if (quad_count == 1) {                                                                      \
        int32_t zero = 0;                                                                       \
        if (index_bytes == 2) {                                                                 \
            write_indices_short((uint16_t *)out_indices, &zero, 1);                             \
        } else {                                                                                \
            write_indices_int((uint32_t *)out_indices, &zero, 1);                               \
        }                                                                                       \
        return;                                                                                 \
    }                                                                                           \
    if (quad_count <= 32) {                                                                     \
        int32_t small_quads[32];                                                                \
        float small_dist[32];                                                                   \
        sort_small_desc(centroids, quad_count, cam_x, cam_y, cam_z, small_quads, small_dist);   \
        if (index_bytes == 2) {                                                                 \
            write_indices_short((uint16_t *)out_indices, small_quads, quad_count);              \
        } else {                                                                                \
            write_indices_int((uint32_t *)out_indices, small_quads, quad_count);                \
        }                                                                                       \
        return;                                                                                 \
    }                                                                                           \
    XenoSortScratch *s = &tls_scratch;                                                          \
    if (!ensure_scratch(s, quad_count)) {                                                       \
        return;                                                                                 \
    }                                                                                           \
    uint32_t *restrict keys_a = s->keys_a;                                                      \
    uint32_t *restrict keys_b = s->keys_b;                                                      \
    int32_t *restrict quads_a = s->quads_a;                                                     \
    int32_t *restrict quads_b = s->quads_b;                                                     \
    for (int32_t i = 0; i < quad_count; i++) {                                                  \
        int32_t c = i * 3;                                                                      \
        float dx = centroids[c] - cam_x;                                                        \
        float dy = centroids[c + 1] - cam_y;                                                    \
        float dz = centroids[c + 2] - cam_z;                                                    \
        float dist_sq = dx * dx + dy * dy + dz * dz;                                            \
        keys_a[i] = float_bits(dist_sq);                                                        \
        quads_a[i] = i;                                                                         \
    }                                                                                           \
    radix_pass_desc(quads_a, keys_a, quads_b, keys_b, quad_count, 0);                           \
    radix_pass_desc(quads_b, keys_b, quads_a, keys_a, quad_count, 8);                           \
    radix_pass_desc(quads_a, keys_a, quads_b, keys_b, quad_count, 16);                          \
    radix_pass_desc(quads_b, keys_b, quads_a, keys_a, quad_count, 24);                          \
    if (index_bytes == 2) {                                                                     \
        write_indices_short((uint16_t *)out_indices, quads_a, quad_count);                      \
    } else {                                                                                    \
        write_indices_int((uint32_t *)out_indices, quads_a, quad_count);                        \
    }                                                                                           \
}

#if XENO_USE_TARGET_CLONES
DEFINE_SORTER_BODY(XENO_TARGET_CLONES, xeno_sort_translucent_impl)

EXPORT void xeno_sort_translucent_quads(
    const float *restrict centroids,
    void *restrict out_indices,
    int32_t quad_count,
    float cam_x,
    float cam_y,
    float cam_z,
    int32_t index_bytes
) {
    xeno_sort_translucent_impl(centroids, out_indices, quad_count, cam_x, cam_y, cam_z, index_bytes);
}
#elif defined(__x86_64__) || defined(_M_X64)
DEFINE_SORTER_BODY(, xeno_sort_translucent_sse2)
DEFINE_SORTER_BODY(__attribute__((target("avx2,fma"))), xeno_sort_translucent_avx2)

typedef void (*XenoSortFn)(const float *restrict, void *restrict, int32_t, float, float, float, int32_t);
static volatile XenoSortFn xeno_sort_dispatch = NULL;

static void init_dispatch(void) {
    __builtin_cpu_init();
    if (__builtin_cpu_supports("avx2") && __builtin_cpu_supports("fma")) {
        xeno_sort_dispatch = xeno_sort_translucent_avx2;
    } else {
        xeno_sort_dispatch = xeno_sort_translucent_sse2;
    }
}

EXPORT void xeno_sort_translucent_quads(
    const float *restrict centroids,
    void *restrict out_indices,
    int32_t quad_count,
    float cam_x,
    float cam_y,
    float cam_z,
    int32_t index_bytes
) {
    XenoSortFn fn = xeno_sort_dispatch;
    if (!fn) {
        init_dispatch();
        fn = xeno_sort_dispatch;
    }
    fn(centroids, out_indices, quad_count, cam_x, cam_y, cam_z, index_bytes);
}
#else
DEFINE_SORTER_BODY(, xeno_sort_translucent_generic)

EXPORT void xeno_sort_translucent_quads(
    const float *restrict centroids,
    void *restrict out_indices,
    int32_t quad_count,
    float cam_x,
    float cam_y,
    float cam_z,
    int32_t index_bytes
) {
    xeno_sort_translucent_generic(centroids, out_indices, quad_count, cam_x, cam_y, cam_z, index_bytes);
}
#endif

static void sort_distance_indices_impl(
    const float *restrict centroids,
    int32_t *restrict out_indices,
    int32_t count,
    float cam_x,
    float cam_y,
    float cam_z
) {
    if (count <= 0) {
        return;
    }
    if (count == 1) {
        out_indices[0] = 0;
        return;
    }
    if (count <= 32) {
        float small_dist[32];
        sort_small_desc(centroids, count, cam_x, cam_y, cam_z, out_indices, small_dist);
        return;
    }
    XenoSortScratch *s = &tls_scratch;
    if (!ensure_scratch(s, count)) {
        return;
    }
    uint32_t *restrict keys_a = s->keys_a;
    uint32_t *restrict keys_b = s->keys_b;
    int32_t *restrict quads_a = s->quads_a;
    int32_t *restrict quads_b = s->quads_b;
    for (int32_t i = 0; i < count; i++) {
        int32_t c = i * 3;
        float dx = centroids[c] - cam_x;
        float dy = centroids[c + 1] - cam_y;
        float dz = centroids[c + 2] - cam_z;
        float dist_sq = dx * dx + dy * dy + dz * dz;
        keys_a[i] = float_bits(dist_sq);
        quads_a[i] = i;
    }
    radix_pass_desc(quads_a, keys_a, quads_b, keys_b, count, 0);
    radix_pass_desc(quads_b, keys_b, quads_a, keys_a, count, 8);
    radix_pass_desc(quads_a, keys_a, quads_b, keys_b, count, 16);
    radix_pass_desc(quads_b, keys_b, out_indices, keys_a, count, 24);
}

#if XENO_USE_TARGET_CLONES
XENO_TARGET_CLONES
static void sort_distance_indices_clones(
    const float *restrict centroids,
    int32_t *restrict out_indices,
    int32_t count,
    float cam_x,
    float cam_y,
    float cam_z
) {
    sort_distance_indices_impl(centroids, out_indices, count, cam_x, cam_y, cam_z);
}

EXPORT void xeno_sort_distance_indices(
    const float *restrict centroids,
    int32_t *restrict out_indices,
    int32_t count,
    float cam_x,
    float cam_y,
    float cam_z
) {
    sort_distance_indices_clones(centroids, out_indices, count, cam_x, cam_y, cam_z);
}
#else
EXPORT void xeno_sort_distance_indices(
    const float *restrict centroids,
    int32_t *restrict out_indices,
    int32_t count,
    float cam_x,
    float cam_y,
    float cam_z
) {
    sort_distance_indices_impl(centroids, out_indices, count, cam_x, cam_y, cam_z);
}
#endif

static inline int vis_mark_visited(uint64_t *restrict visited, int idx) {
    int word = idx >> 6;
    uint64_t bit = 1ULL << (idx & 63);
    uint64_t prev = visited[word];
    if ((prev & bit) != 0ULL) {
        return 0;
    }
    visited[word] = prev | bit;
    return 1;
}

static inline uint64_t vis_pair_mask(int touched) {
    static const int opp[6] = {1, 0, 3, 2, 5, 4};
    uint64_t mask = 0ULL;
    int rem = touched;
    while (rem != 0) {
        int f1 = __builtin_ctz((unsigned)rem);
        rem &= ~(1 << f1);
        int o1 = opp[f1];
        int others = rem;
        while (others != 0) {
            int f2 = __builtin_ctz((unsigned)others);
            others &= ~(1 << f2);
            mask |= 1ULL << (f2 * 6 + o1);
            mask |= 1ULL << (f1 * 6 + opp[f2]);
        }
    }
    return mask;
}

EXPORT uint64_t xeno_resolve_vis_graph(const uint64_t *restrict opaque_bits) {
    uint64_t visited[64];
    int16_t stack[4096];
    memcpy(visited, opaque_bits, sizeof(visited));

    int open = 0;
    if ((opaque_bits[0] & opaque_bits[1] & opaque_bits[2] & opaque_bits[3]) != ~0ULL) open |= 1 << 0;
    if ((opaque_bits[60] & opaque_bits[61] & opaque_bits[62] & opaque_bits[63]) != ~0ULL) open |= 1 << 1;
    for (int y = 0; y < 16; y++) {
        if ((opaque_bits[y << 2] & 0xFFFFULL) != 0xFFFFULL) { open |= 1 << 2; break; }
    }
    for (int y = 0; y < 16; y++) {
        if ((opaque_bits[(y << 2) | 3] & 0xFFFF000000000000ULL) != 0xFFFF000000000000ULL) { open |= 1 << 3; break; }
    }
    for (int w = 0; w < 64; w++) {
        if ((opaque_bits[w] & 0x0001000100010001ULL) != 0x0001000100010001ULL) { open |= 1 << 4; break; }
    }
    for (int w = 0; w < 64; w++) {
        if ((opaque_bits[w] & 0x8000800080008000ULL) != 0x8000800080008000ULL) { open |= 1 << 5; break; }
    }
    if (open == 0) {
        return 0ULL;
    }

    const uint64_t full_mask = (1ULL << 36) - 1ULL;
    uint64_t vis_mask = 0ULL;

    while (open != 0) {
        int face = __builtin_ctz((unsigned)open);
        open &= ~(1 << face);
        int min_x = 0, min_y = 0, min_z = 0;
        int max_x = 15, max_y = 15, max_z = 15;
        switch (face) {
            case 0: max_y = 0; break;
            case 1: min_y = 15; break;
            case 2: max_z = 0; break;
            case 3: min_z = 15; break;
            case 4: max_x = 0; break;
            case 5: min_x = 15; break;
            default: break;
        }
        for (int y = min_y; y <= max_y; y++) {
            for (int z = min_z; z <= max_z; z++) {
                for (int x = min_x; x <= max_x; x++) {
                    int idx = x | (z << 4) | (y << 8);
                    if (!vis_mark_visited(visited, idx)) {
                        continue;
                    }
                    int sp = 0;
                    stack[sp++] = (int16_t)idx;
                    int touched = 0;
                    while (sp > 0) {
                        int pos = stack[--sp] & 0xFFF;
                        int px = pos & 15;
                        int pz = (pos >> 4) & 15;
                        int py = (pos >> 8) & 15;
                        if (py == 0) touched |= 1 << 0; else if (vis_mark_visited(visited, pos - 256)) stack[sp++] = (int16_t)(pos - 256);
                        if (py == 15) touched |= 1 << 1; else if (vis_mark_visited(visited, pos + 256)) stack[sp++] = (int16_t)(pos + 256);
                        if (pz == 0) touched |= 1 << 2; else if (vis_mark_visited(visited, pos - 16)) stack[sp++] = (int16_t)(pos - 16);
                        if (pz == 15) touched |= 1 << 3; else if (vis_mark_visited(visited, pos + 16)) stack[sp++] = (int16_t)(pos + 16);
                        if (px == 0) touched |= 1 << 4; else if (vis_mark_visited(visited, pos - 1)) stack[sp++] = (int16_t)(pos - 1);
                        if (px == 15) touched |= 1 << 5; else if (vis_mark_visited(visited, pos + 1)) stack[sp++] = (int16_t)(pos + 1);
                    }
                    if (touched == 0x3F) {
                        return full_mask;
                    }
                    if (__builtin_popcount((unsigned)touched) > 1) {
                        vis_mask |= vis_pair_mask(touched);
                        if (vis_mask == full_mask) {
                            return full_mask;
                        }
                    }
                }
            }
        }
    }
    return vis_mask;
}

EXPORT void xeno_pack_section_infos(
    const int32_t *restrict xyz,
    const float *restrict vis,
    uint8_t *restrict out_buf,
    int32_t count,
    int32_t stride
) {
    for (int32_t i = 0; i < count; i++) {
        uint8_t *dst = out_buf + (size_t)i * (size_t)stride;
        int32_t i3 = i * 3;
        memcpy(dst, &xyz[i3], 12);
        memcpy(dst + 12, &vis[i], 4);
    }
}

EXPORT void xeno_pack_indexed_draws(
    const int32_t *restrict draws,
    uint8_t *restrict out_buf,
    int32_t count,
    int32_t stride
) {
    if (stride == 20) {
        memcpy(out_buf, draws, (size_t)count * 20);
        return;
    }
    for (int32_t i = 0; i < count; i++) {
        memcpy(out_buf + (size_t)i * (size_t)stride, &draws[i * 5], 20);
    }
}

EXPORT void xeno_blend_tint_slice(
    const uint32_t *restrict raw_slice,
    uint32_t *restrict out_slice,
    int32_t radius
) {
    int32_t raw_dim = 16 + 2 * radius;
    int32_t win = 2 * radius + 1;
    int32_t count = win * win;
    int32_t h_r[30 * 16];
    int32_t h_g[30 * 16];
    int32_t h_b[30 * 16];

    for (int32_t rz = 0; rz < raw_dim; rz++) {
        const uint32_t *row = raw_slice + rz * raw_dim;
        int32_t sr = 0, sg = 0, sb = 0;
        for (int32_t dx = 0; dx < win; dx++) {
            uint32_t c = row[dx];
            sr += (int32_t)((c >> 16) & 0xFF);
            sg += (int32_t)((c >> 8) & 0xFF);
            sb += (int32_t)(c & 0xFF);
        }
        h_r[rz * 16] = sr;
        h_g[rz * 16] = sg;
        h_b[rz * 16] = sb;
        for (int32_t x = 1; x < 16; x++) {
            uint32_t add_c = row[x + win - 1];
            uint32_t sub_c = row[x - 1];
            sr += (int32_t)((add_c >> 16) & 0xFF) - (int32_t)((sub_c >> 16) & 0xFF);
            sg += (int32_t)((add_c >> 8) & 0xFF) - (int32_t)((sub_c >> 8) & 0xFF);
            sb += (int32_t)(add_c & 0xFF) - (int32_t)(sub_c & 0xFF);
            h_r[rz * 16 + x] = sr;
            h_g[rz * 16 + x] = sg;
            h_b[rz * 16 + x] = sb;
        }
    }

    for (int32_t x = 0; x < 16; x++) {
        int32_t sr = 0, sg = 0, sb = 0;
        for (int32_t dz = 0; dz < win; dz++) {
            sr += h_r[dz * 16 + x];
            sg += h_g[dz * 16 + x];
            sb += h_b[dz * 16 + x];
        }
        out_slice[x] = 0xFF000000U | ((uint32_t)(sr / count) << 16) | ((uint32_t)(sg / count) << 8) | (uint32_t)(sb / count);
        for (int32_t z = 1; z < 16; z++) {
            int32_t add_idx = (z + win - 1) * 16 + x;
            int32_t sub_idx = (z - 1) * 16 + x;
            sr += h_r[add_idx] - h_r[sub_idx];
            sg += h_g[add_idx] - h_g[sub_idx];
            sb += h_b[add_idx] - h_b[sub_idx];
            out_slice[z * 16 + x] = 0xFF000000U | ((uint32_t)(sr / count) << 16) | ((uint32_t)(sg / count) << 8) | (uint32_t)(sb / count);
        }
    }
}

