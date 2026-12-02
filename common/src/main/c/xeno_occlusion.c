#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <math.h>

#ifdef _WIN32
  #define EXPORT __declspec(dllexport)
#else
  #define EXPORT __attribute__((visibility("default")))
#endif

#if defined(__x86_64__) || defined(_M_X64)
  #if defined(__linux__) && !defined(__ANDROID__)
    #define XENO_TARGET_CLONES __attribute__((target_clones("default", "avx2")))
  #else
    #define XENO_TARGET_CLONES
  #endif
#else
  #define XENO_TARGET_CLONES
#endif

static const int32_t DIR_DX[6] = { 0,  0,  0,  0, -1,  1};
static const int32_t DIR_DY[6] = {-1,  1,  0,  0,  0,  0};
static const int32_t DIR_DZ[6] = { 0,  0, -1,  1,  0,  0};
static const uint8_t DIR_OPP[6] = { 1,  0,  3,  2,  5,  4};

static inline int32_t abs_i32(int32_t v) {
    return v < 0 ? -v : v;
}

static inline int32_t floor_div_i32(double v) {
    int32_t i = (int32_t)v;
    return v < (double)i ? i - 1 : i;
}

static inline int32_t floor_mod_i32(int32_t a, int32_t b) {
    int32_t r = a % b;
    return r < 0 ? r + b : r;
}

static inline int32_t contains_section(
    int32_t sx,
    int32_t sy,
    int32_t sz,
    int32_t storage_cx,
    int32_t storage_cz,
    int32_t radius,
    int32_t min_sy,
    int32_t max_sy
) {
    if (sy < min_sy || sy > max_sy) {
        return 0;
    }
    if (sx < storage_cx - radius || sx > storage_cx + radius) {
        return 0;
    }
    if (sz < storage_cz - radius || sz > storage_cz + radius) {
        return 0;
    }
    return 1;
}

static inline int32_t get_section_index(
    int32_t sx,
    int32_t sy,
    int32_t sz,
    int32_t min_sy,
    int32_t grid_y,
    int32_t grid_xz
) {
    int32_t mx = floor_mod_i32(sx, grid_xz);
    int32_t my = sy - min_sy;
    int32_t mz = floor_mod_i32(sz, grid_xz);
    return (mz * grid_y + my) * grid_xz + mx;
}

static inline int32_t is_in_view_distance(
    int32_t cam_sx,
    int32_t cam_sz,
    int32_t view_dist,
    int32_t sx,
    int32_t sz
) {
    int64_t dx = (int64_t)(abs_i32(sx - cam_sx) - 1);
    if (dx < 0) dx = 0;
    int64_t dz = (int64_t)(abs_i32(sz - cam_sz) - 1);
    if (dz < 0) dz = 0;
    int64_t max_sq = (int64_t)view_dist * (int64_t)view_dist;
    return (dx * dx + dz * dz) < max_sq;
}

EXPORT int32_t xeno_run_occlusion_bfs(
    int32_t total_sections,
    int32_t grid_xz,
    int32_t grid_y,
    int32_t min_sy,
    int32_t max_sy,
    int32_t radius,
    int32_t view_dist,
    int32_t storage_cx,
    int32_t storage_cz,
    int32_t cam_sx,
    int32_t cam_sy,
    int32_t cam_sz,
    double cam_x,
    double cam_y,
    double cam_z,
    int32_t smart_cull,
    int32_t is_full_reset,
    const int32_t *restrict sec_coords,
    const uint64_t *restrict vis_masks,
    const uint8_t *restrict sec_flags,
    uint8_t *restrict visited,
    uint8_t *restrict in_tree,
    uint8_t *restrict source_dirs,
    uint8_t *restrict node_dirs,
    int32_t *restrict steps,
    int32_t *restrict queue,
    const int32_t *restrict seed_indices,
    const uint8_t *restrict seed_dirs,
    const uint8_t *restrict seed_src_dirs,
    int32_t seed_count,
    int32_t *restrict out_tree_indices,
    int32_t *restrict out_tree_count_ptr,
    int32_t *restrict out_waiting_indices,
    int32_t *restrict out_waiting_count_ptr,
    int32_t *restrict out_empty_indices,
    int32_t *restrict out_empty_count_ptr
) {
    if (total_sections <= 0) {
        if (is_full_reset) {
            *out_tree_count_ptr = 0;
        }
        *out_waiting_count_ptr = 0;
        *out_empty_count_ptr = 0;
        return 0;
    }

    if (is_full_reset) {
        memset(visited, 0, (size_t)total_sections);
        memset(in_tree, 0, (size_t)total_sections);
        memset(source_dirs, 0, (size_t)total_sections);
        memset(node_dirs, 0, (size_t)total_sections);
        *out_tree_count_ptr = 0;
    }

    if (seed_count <= 0) {
        *out_waiting_count_ptr = 0;
        *out_empty_count_ptr = 0;
        return *out_tree_count_ptr;
    }

    int32_t q_head = 0;
    int32_t q_tail = 0;

    if (is_full_reset) {
        for (int32_t i = 0; i < seed_count; i++) {
            int32_t idx = seed_indices[i];
            if ((uint32_t)idx >= (uint32_t)total_sections) {
                continue;
            }
            if ((visited[idx] & 1u) == 0) {
                visited[idx] = 3u;
                source_dirs[idx] = seed_src_dirs[i];
                node_dirs[idx] = seed_dirs[i];
                steps[idx] = 0;
                queue[q_tail++] = idx;
            } else {
                source_dirs[idx] |= seed_src_dirs[i];
            }
        }
    } else {
        for (int32_t i = 0; i < seed_count; i++) {
            int32_t idx = seed_indices[i];
            if ((uint32_t)idx >= (uint32_t)total_sections) {
                continue;
            }
            uint8_t v = visited[idx];
            if ((v & 1u) != 0 && (v & 2u) == 0 && q_tail < total_sections) {
                visited[idx] = v | 2u;
                queue[q_tail++] = idx;
            }
        }
    }

    int32_t tree_count = *out_tree_count_ptr;
    int32_t waiting_count = 0;
    int32_t empty_count = 0;

    int64_t cam_bx = (int64_t)cam_sx * 16 + 8;
    int64_t cam_by = (int64_t)cam_sy * 16 + 8;
    int64_t cam_bz = (int64_t)cam_sz * 16 + 8;
    double min_y_blocks = (double)((int64_t)min_sy * 16);
    double max_y_blocks = (double)((int64_t)(max_sy + 1) * 16);
    const double ceiled_diag = 28.0;
    const int32_t row_stride = grid_y * grid_xz;

    while (q_head < q_tail) {
        int32_t curr_idx = queue[q_head++];
        visited[curr_idx] &= 1u;
        uint8_t flags = sec_flags[curr_idx];

        if ((flags & 1u) == 0) {
            out_waiting_indices[waiting_count++] = curr_idx;
            continue;
        }

        if ((flags & 2u) == 0) {
            if (!in_tree[curr_idx]) {
                in_tree[curr_idx] = 1;
                out_tree_indices[tree_count++] = curr_idx;
            }
        } else {
            out_empty_indices[empty_count++] = curr_idx;
        }

        const int32_t *coord = sec_coords + (size_t)curr_idx * 3;
        int32_t sx = coord[0];
        int32_t sy = coord[1];
        int32_t sz = coord[2];

        int32_t need_corner_check = smart_cull && (
            abs_i32(sx - cam_sx) > 3 ||
            abs_i32(sy - cam_sy) > 3 ||
            abs_i32(sz - cam_sz) > 3
        );

        uint8_t cur_src = source_dirs[curr_idx];
        uint8_t cur_dirs = node_dirs[curr_idx];
        uint64_t cur_vis = vis_masks[curr_idx];
        int32_t cur_step = steps[curr_idx];

        int64_t sb_x = (int64_t)sx * 16;
        int64_t sb_y = (int64_t)sy * 16;
        int64_t sb_z = (int64_t)sz * 16;

        int32_t curr_mx = floor_mod_i32(sx, grid_xz);
        int32_t curr_mz = floor_mod_i32(sz, grid_xz);
        int32_t dir_delta[6] = {
            -grid_xz,
            grid_xz,
            curr_mz == 0 ? (grid_xz - 1) * row_stride : -row_stride,
            (curr_mz + 1 == grid_xz) ? -(grid_xz - 1) * row_stride : row_stride,
            curr_mx == 0 ? (grid_xz - 1) : -1,
            (curr_mx + 1 == grid_xz) ? -(grid_xz - 1) : 1
        };

        for (int32_t out_dir = 0; out_dir < 6; out_dir++) {
            if (smart_cull && ((cur_dirs >> DIR_OPP[out_dir]) & 1u)) {
                continue;
            }

            if (smart_cull && cur_src != 0) {
                uint8_t row = (uint8_t)((cur_vis >> (out_dir * 6)) & 0x3Fu);
                if ((row & cur_src) == 0) {
                    continue;
                }
            }

            int32_t nx = sx + DIR_DX[out_dir];
            int32_t ny = sy + DIR_DY[out_dir];
            int32_t nz = sz + DIR_DZ[out_dir];

            if (!contains_section(nx, ny, nz, storage_cx, storage_cz, radius, min_sy, max_sy)) {
                continue;
            }
            if (!is_in_view_distance(cam_sx, cam_sz, view_dist, nx, nz)) {
                continue;
            }

            int32_t nbr_idx = curr_idx + dir_delta[out_dir];

            if (need_corner_check) {
                int32_t axis = out_dir >> 1;
                int32_t fx = (axis == 2) ? (cam_bx > sb_x) : (cam_bx < sb_x);
                int32_t fy = (axis == 0) ? (cam_by > sb_y) : (cam_by < sb_y);
                int32_t fz = (axis == 1) ? (cam_bz > sb_z) : (cam_bz < sb_z);

                double px = (double)(sb_x + (fx ? 16 : 0));
                double py = (double)(sb_y + (fy ? 16 : 0));
                double pz = (double)(sb_z + (fz ? 16 : 0));

                double rdx = cam_x - px;
                double rdy = cam_y - py;
                double rdz = cam_z - pz;
                double len = sqrt(rdx * rdx + rdy * rdy + rdz * rdz);
                double step_x = 0.0, step_y = 0.0, step_z = 0.0;
                if (len > 0.0) {
                    double scale = ceiled_diag / len;
                    step_x = rdx * scale;
                    step_y = rdy * scale;
                    step_z = rdz * scale;
                }

                int32_t ray_ok = 1;
                for (;;) {
                    double dx = px - cam_x;
                    double dy = py - cam_y;
                    double dz = pz - cam_z;
                    if ((dx * dx + dy * dy + dz * dz) <= 3600.0) {
                        break;
                    }
                    px += step_x;
                    py += step_y;
                    pz += step_z;
                    if (py > max_y_blocks || py < min_y_blocks) {
                        break;
                    }
                    int32_t rsx = floor_div_i32(px / 16.0);
                    int32_t rsy = floor_div_i32(py / 16.0);
                    int32_t rsz = floor_div_i32(pz / 16.0);
                    if (!contains_section(rsx, rsy, rsz, storage_cx, storage_cz, radius, min_sy, max_sy)) {
                        ray_ok = 0;
                        break;
                    }
                    int32_t r_idx = get_section_index(rsx, rsy, rsz, min_sy, grid_y, grid_xz);
                    if ((visited[r_idx] & 1u) == 0) {
                        ray_ok = 0;
                        break;
                    }
                }
                if (!ray_ok) {
                    continue;
                }
            }

            uint8_t nbr_v = visited[nbr_idx];
            if ((nbr_v & 1u) != 0) {
                source_dirs[nbr_idx] |= (uint8_t)(1u << out_dir);
            } else if (q_tail < total_sections) {
                visited[nbr_idx] = 3u;
                source_dirs[nbr_idx] = (uint8_t)(1u << out_dir);
                node_dirs[nbr_idx] = (uint8_t)(cur_dirs | (1u << out_dir));
                steps[nbr_idx] = cur_step + 1;
                queue[q_tail++] = nbr_idx;
            }
        }
    }

    *out_tree_count_ptr = tree_count;
    *out_waiting_count_ptr = waiting_count;
    *out_empty_count_ptr = empty_count;
    return tree_count;
}

XENO_TARGET_CLONES
static void frustum_cull_sections_impl(
    const int32_t *restrict tree_indices,
    int32_t tree_count,
    const int32_t *restrict sec_coords,
    const uint8_t *restrict sec_flags,
    const float *restrict planes,
    double cam_x,
    double cam_y,
    double cam_z,
    int32_t nearby_cx,
    int32_t nearby_cy,
    int32_t nearby_cz,
    int32_t nearby_margin,
    int32_t *restrict out_visible_indices,
    int32_t *restrict out_visible_count_ptr,
    int32_t *restrict out_nearby_indices,
    int32_t *restrict out_nearby_count_ptr
) {
    const float p0_nx = planes[0],  p0_ny = planes[1],  p0_nz = planes[2],  p0_cd = planes[3];
    const float p1_nx = planes[4],  p1_ny = planes[5],  p1_nz = planes[6],  p1_cd = planes[7];
    const float p2_nx = planes[8],  p2_ny = planes[9],  p2_nz = planes[10], p2_cd = planes[11];
    const float p3_nx = planes[12], p3_ny = planes[13], p3_nz = planes[14], p3_cd = planes[15];
    const float p4_nx = planes[16], p4_ny = planes[17], p4_nz = planes[18], p4_cd = planes[19];
    const float p5_nx = planes[20], p5_ny = planes[21], p5_nz = planes[22], p5_cd = planes[23];

    int32_t vis_count = 0;
    int32_t near_count = 0;

    for (int32_t i = 0; i < tree_count; i++) {
        int32_t idx = tree_indices[i];
        if ((sec_flags[idx] & 2u) != 0) {
            continue;
        }
        const int32_t *c = sec_coords + (size_t)idx * 3;
        int64_t bx = (int64_t)c[0] * 16;
        int64_t by = (int64_t)c[1] * 16;
        int64_t bz = (int64_t)c[2] * 16;

        float rx = (float)((double)(bx + 8) - cam_x);
        float ry = (float)((double)(by + 8) - cam_y);
        float rz = (float)((double)(bz + 8) - cam_z);

        float v0 = p0_nx * rx + p0_ny * ry + p0_nz * rz + p0_cd;
        float v1 = p1_nx * rx + p1_ny * ry + p1_nz * rz + p1_cd;
        float v2 = p2_nx * rx + p2_ny * ry + p2_nz * rz + p2_cd;
        float v3 = p3_nx * rx + p3_ny * ry + p3_nz * rz + p3_cd;
        float v4 = p4_nx * rx + p4_ny * ry + p4_nz * rz + p4_cd;
        float v5 = p5_nx * rx + p5_ny * ry + p5_nz * rz + p5_cd;

        uint32_t b0, b1, b2, b3, b4, b5;
        memcpy(&b0, &v0, 4);
        memcpy(&b1, &v1, 4);
        memcpy(&b2, &v2, 4);
        memcpy(&b3, &v3, 4);
        memcpy(&b4, &v4, 4);
        memcpy(&b5, &v5, 4);

        if (((b0 | b1 | b2 | b3 | b4 | b5) & 0x80000000u) == 0) {
            out_visible_indices[vis_count++] = idx;
            if (nearby_cx > (bx - nearby_margin) && nearby_cx < (bx + 16 + nearby_margin) &&
                nearby_cy > (by - nearby_margin) && nearby_cy < (by + 16 + nearby_margin) &&
                nearby_cz > (bz - nearby_margin) && nearby_cz < (bz + 16 + nearby_margin)) {
                out_nearby_indices[near_count++] = idx;
            }
        }
    }

    *out_visible_count_ptr = vis_count;
    *out_nearby_count_ptr = near_count;
}

EXPORT void xeno_frustum_cull_sections(
    const int32_t *restrict tree_indices,
    int32_t tree_count,
    const int32_t *restrict sec_coords,
    const uint8_t *restrict sec_flags,
    const float *restrict planes,
    double cam_x,
    double cam_y,
    double cam_z,
    int32_t nearby_cx,
    int32_t nearby_cy,
    int32_t nearby_cz,
    int32_t nearby_margin,
    int32_t *restrict out_visible_indices,
    int32_t *restrict out_visible_count_ptr,
    int32_t *restrict out_nearby_indices,
    int32_t *restrict out_nearby_count_ptr
) {
    frustum_cull_sections_impl(
        tree_indices, tree_count, sec_coords, sec_flags, planes,
        cam_x, cam_y, cam_z,
        nearby_cx, nearby_cy, nearby_cz, nearby_margin,
        out_visible_indices, out_visible_count_ptr,
        out_nearby_indices, out_nearby_count_ptr
    );
}
