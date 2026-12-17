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

package com.xeno.client.common.render.chunk;

public interface XenoSectionTaskExtension {
    boolean xeno$isImportant();

    void xeno$setImportant(boolean important);

    long xeno$getEstimatedDurationNs();

    void xeno$setEstimatedDurationNs(long durationNs);

    void xeno$attachBatch(XenoCompileBatch batch);

    boolean xeno$tryClaim();

    void xeno$resetQueued();

    boolean xeno$isUnclaimed();

    boolean xeno$isMarkedCancelled();

    boolean xeno$isCompleted();

    void xeno$markFinished();
}
