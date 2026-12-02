/*
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.xeno.client.common.render.chunk;

import com.mojang.blaze3d.vertex.CompactVectorArray;
import com.xeno.client.common.memory.MemoryAccess;

import java.io.InputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

public final class XenoNativeSorter {
    private static final MethodHandle SORT_HANDLE;
    private static final MethodHandle SORT_DISTANCE_HANDLE;
    private static final MethodHandle RESOLVE_VIS_HANDLE;
    private static final MethodHandle PACK_SECTIONS_HANDLE;
    private static final MethodHandle PACK_DRAWS_HANDLE;
    private static final MethodHandle BLEND_TINT_HANDLE;
    private static final SymbolLookup LOOKUP;
    private static final boolean AVAILABLE;
    private static final ThreadLocal<NativeScratch> TLS_SCRATCH = ThreadLocal.withInitial(NativeScratch::new);

    static {
        SymbolLookup libLookup = null;
        MethodHandle sortH = null;
        MethodHandle distH = null;
        MethodHandle visH = null;
        MethodHandle secH = null;
        MethodHandle drawH = null;
        MethodHandle tintH = null;
        boolean ok = false;
        try {
            String resourcePath = resolveResourcePath();
            if (resourcePath != null) {
                try (InputStream in = XenoNativeSorter.class.getResourceAsStream(resourcePath)) {
                    if (in != null) {
                        String suffix = resourcePath.substring(resourcePath.lastIndexOf('.'));
                        Path tempFile = Files.createTempFile("xeno_native_", suffix);
                        tempFile.toFile().deleteOnExit();
                        Files.copy(in, tempFile, StandardCopyOption.REPLACE_EXISTING);
                        SymbolLookup lookup = SymbolLookup.libraryLookup(tempFile, Arena.global());
                        libLookup = lookup;
                        Linker linker = Linker.nativeLinker();

                        MemorySegment sortSym = lookup.find("xeno_sort_translucent_quads").orElse(null);
                        MemorySegment distSym = lookup.find("xeno_sort_distance_indices").orElse(null);
                        MemorySegment visSym = lookup.find("xeno_resolve_vis_graph").orElse(null);
                        MemorySegment secSym = lookup.find("xeno_pack_section_infos").orElse(null);
                        MemorySegment drawSym = lookup.find("xeno_pack_indexed_draws").orElse(null);
                        MemorySegment tintSym = lookup.find("xeno_blend_tint_slice").orElse(null);

                        if (sortSym != null) {
                            sortH = linker.downcallHandle(sortSym, FunctionDescriptor.ofVoid(
                                    ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
                                    ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT,
                                    ValueLayout.JAVA_INT
                            ));
                            ok = true;
                        }
                        if (distSym != null) {
                            distH = linker.downcallHandle(distSym, FunctionDescriptor.ofVoid(
                                    ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT,
                                    ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT, ValueLayout.JAVA_FLOAT
                            ));
                        }
                        if (visSym != null) {
                            visH = linker.downcallHandle(visSym, FunctionDescriptor.of(
                                    ValueLayout.JAVA_LONG, ValueLayout.ADDRESS
                            ));
                        }
                        if (secSym != null) {
                            secH = linker.downcallHandle(secSym, FunctionDescriptor.ofVoid(
                                    ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                                    ValueLayout.JAVA_INT, ValueLayout.JAVA_INT
                            ));
                        }
                        if (drawSym != null) {
                            drawH = linker.downcallHandle(drawSym, FunctionDescriptor.ofVoid(
                                    ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT
                            ));
                        }
                        if (tintSym != null) {
                            tintH = linker.downcallHandle(tintSym, FunctionDescriptor.ofVoid(
                                    ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT
                            ));
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            sortH = null;
            distH = null;
            visH = null;
            secH = null;
            drawH = null;
            tintH = null;
            ok = false;
        }
        SORT_HANDLE = sortH;
        SORT_DISTANCE_HANDLE = distH;
        RESOLVE_VIS_HANDLE = visH;
        PACK_SECTIONS_HANDLE = secH;
        PACK_DRAWS_HANDLE = drawH;
        BLEND_TINT_HANDLE = tintH;
        LOOKUP = libLookup;
        AVAILABLE = ok;
    }

    private XenoNativeSorter() {
    }

    public static boolean isAvailable() {
        return AVAILABLE;
    }

    public static SymbolLookup getSymbolLookup() {
        return LOOKUP;
    }

    public static boolean sortAndWrite(
            float[] centroids,
            long outPtr,
            long outByteSize,
            int quadCount,
            float camX,
            float camY,
            float camZ,
            int indexBytes
    ) {
        if (!AVAILABLE || SORT_HANDLE == null) {
            return false;
        }
        try {
            int floatCount = quadCount * 3;
            long inAddr = TLS_SCRATCH.get().ensureA((long) floatCount * 4L);
            MemoryAccess.copyFromFloatArray(centroids, 0, inAddr, floatCount);
            SORT_HANDLE.invokeExact(
                    MemorySegment.ofAddress(inAddr),
                    MemorySegment.ofAddress(outPtr),
                    quadCount, camX, camY, camZ, indexBytes
            );
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int[] sortDistanceIndices(CompactVectorArray points, int count, float camX, float camY, float camZ) {
        if (!AVAILABLE || SORT_DISTANCE_HANDLE == null) {
            return null;
        }
        try {
            NativeScratch scratch = TLS_SCRATCH.get();
            long inAddr = scratch.ensureA((long) count * 12L);
            long outAddr = scratch.ensureB((long) count * 4L);
            MemoryAccess.copyFromFloatArray(points.contents, 0, inAddr, count * 3);
            SORT_DISTANCE_HANDLE.invokeExact(
                    MemorySegment.ofAddress(inAddr),
                    MemorySegment.ofAddress(outAddr),
                    count, camX, camY, camZ
            );
            int[] result = new int[count];
            MemoryAccess.copyToIntArray(outAddr, result, 0, count);
            return result;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static long resolveVisGraph(long[] opaqueBits) {
        if (!AVAILABLE || RESOLVE_VIS_HANDLE == null) {
            return -1L;
        }
        try {
            long addr = TLS_SCRATCH.get().ensureA(512L);
            MemoryAccess.copyFromLongArray(opaqueBits, 0, addr, 64);
            return (long) RESOLVE_VIS_HANDLE.invokeExact(MemorySegment.ofAddress(addr));
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    public static boolean packSectionInfosPtr(long xyzAddr, long visAddr, ByteBuffer outBuf, int count, int stride) {
        if (!AVAILABLE || PACK_SECTIONS_HANDLE == null || !outBuf.isDirect()) {
            return false;
        }
        try {
            long outAddr = MemoryAccess.getAddress(outBuf);
            if (outAddr == 0L) {
                return false;
            }
            PACK_SECTIONS_HANDLE.invokeExact(
                    MemorySegment.ofAddress(xyzAddr),
                    MemorySegment.ofAddress(visAddr),
                    MemorySegment.ofAddress(outAddr),
                    count, stride
            );
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean packIndexedDrawsPtr(long drawsAddr, ByteBuffer outBuf, int count, int stride) {
        if (!AVAILABLE || PACK_DRAWS_HANDLE == null || !outBuf.isDirect()) {
            return false;
        }
        try {
            long outAddr = MemoryAccess.getAddress(outBuf);
            if (outAddr == 0L) {
                return false;
            }
            PACK_DRAWS_HANDLE.invokeExact(
                    MemorySegment.ofAddress(drawsAddr),
                    MemorySegment.ofAddress(outAddr),
                    count, stride
            );
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean blendTintSlice(int[] rawSlice, int[] outSlice, int radius) {
        if (!AVAILABLE || BLEND_TINT_HANDLE == null) {
            return false;
        }
        try {
            int rawDim = 16 + 2 * radius;
            int rawLen = rawDim * rawDim;
            NativeScratch scratch = TLS_SCRATCH.get();
            long inAddr = scratch.ensureA((long) rawLen * 4L);
            long outAddr = scratch.ensureB(256L * 4L);
            MemoryAccess.copyFromIntArray(rawSlice, 0, inAddr, rawLen);
            BLEND_TINT_HANDLE.invokeExact(
                    MemorySegment.ofAddress(inAddr),
                    MemorySegment.ofAddress(outAddr),
                    radius
            );
            MemoryAccess.copyToIntArray(outAddr, outSlice, 0, 256);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String resolveResourcePath() {
        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String osArch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        String arch;
        if (osArch.equals("amd64") || osArch.equals("x86_64")) {
            arch = "x86_64";
        } else if (osArch.equals("aarch64") || osArch.equals("arm64")) {
            arch = "aarch64";
        } else {
            return null;
        }
        if (osName.contains("win") && arch.equals("x86_64")) {
            return "/natives/windows-x86_64/xeno_native.dll";
        }
        if (osName.contains("linux")) {
            return "/natives/linux-" + arch + "/libxeno_native.so";
        }
        if (osName.contains("mac") || osName.contains("darwin")) {
            return "/natives/macos-" + arch + "/libxeno_native.dylib";
        }
        return null;
    }

    private static final class NativeScratch {
        private long addrA = 0L;
        private long capA = 0L;
        private long addrB = 0L;
        private long capB = 0L;

        long ensureA(long neededBytes) {
            if (this.capA < neededBytes) {
                long newCap = Math.max(neededBytes, Math.max(4096L, this.capA * 2L));
                this.addrA = MemoryAccess.reallocateMemory(this.addrA, newCap);
                this.capA = newCap;
            }
            return this.addrA;
        }

        long ensureB(long neededBytes) {
            if (this.capB < neededBytes) {
                long newCap = Math.max(neededBytes, Math.max(4096L, this.capB * 2L));
                this.addrB = MemoryAccess.reallocateMemory(this.addrB, newCap);
                this.capB = newCap;
            }
            return this.addrB;
        }
    }
}
