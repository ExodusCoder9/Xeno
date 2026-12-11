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

public final class XenoSectionStagingCoordinator {
    private static volatile XenoStagingAccess ACTIVE_DISPATCHER;
    private static volatile boolean STAGING_PRESSURED;

    private XenoSectionStagingCoordinator() {
    }

    public static void setActiveDispatcher(XenoStagingAccess dispatcher) {
        ACTIVE_DISPATCHER = dispatcher;
        STAGING_PRESSURED = false;
    }

    public static void awaitSpace() {
        STAGING_PRESSURED = true;
        XenoStagingAccess dispatcher = ACTIVE_DISPATCHER;
        if (dispatcher != null) {
            dispatcher.xeno$awaitSpace();
        } else {
            Thread.onSpinWait();
        }
    }

    public static void signalSpaceAvailable() {
        STAGING_PRESSURED = false;
        XenoStagingAccess dispatcher = ACTIVE_DISPATCHER;
        if (dispatcher != null) {
            dispatcher.xeno$signalSpaceAvailable();
        }
    }

    public static boolean isStagingPressured() {
        return STAGING_PRESSURED;
    }
}
