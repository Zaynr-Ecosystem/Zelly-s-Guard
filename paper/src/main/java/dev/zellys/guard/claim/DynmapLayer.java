/*
 * Copyright (c) 2026 Zar
 *
 * This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
 *
 * Zelly's Guard is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version. It is distributed WITHOUT ANY
 * WARRANTY. See the LICENSE file at the root of this repository.
 */
package dev.zellys.guard.claim;

import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import java.util.List;
import org.dynmap.DynmapCommonAPI;
import org.dynmap.DynmapCommonAPIListener;
import org.dynmap.markers.AreaMarker;
import org.dynmap.markers.MarkerSet;

final class DynmapLayer extends DynmapCommonAPIListener implements ClaimMapMarkers.Layer {
    private static final String SET_ID = "zguard.claims";

    private final String label;
    private final int rgb;
    private volatile DynmapCommonAPI api;

    DynmapLayer(String label, int rgb) {
        this.label = label;
        this.rgb = rgb;
        DynmapCommonAPIListener.register(this);
    }

    @Override
    public void apiEnabled(DynmapCommonAPI api) {
        this.api = api;
    }

    @Override
    public void apiDisabled(DynmapCommonAPI api) {
        this.api = null;
    }

    @Override
    public void update(List<Region> claims) {
        DynmapCommonAPI current = api;
        if (current == null || current.getMarkerAPI() == null) {
            return;
        }
        MarkerSet set = current.getMarkerAPI().getMarkerSet(SET_ID);
        if (set != null) {
            set.deleteMarkerSet();
        }
        set = current.getMarkerAPI().createMarkerSet(SET_ID, label, null, false);
        if (set == null) {
            return;
        }
        for (Region region : claims) {
            Cuboid c = (Cuboid) region.shape();
            AreaMarker marker = set.createAreaMarker(region.id().toString(), ClaimMapMarkers.ownerName(region), false,
                    c.world().getName(),
                    new double[] {c.minX(), c.maxX() + 1},
                    new double[] {c.minZ(), c.maxZ() + 1}, false);
            if (marker != null) {
                marker.setLineStyle(2, 1.0, rgb);
                marker.setFillStyle(0.25, rgb);
            }
        }
    }

    @Override
    public void clear() {
        DynmapCommonAPI current = api;
        if (current != null && current.getMarkerAPI() != null) {
            MarkerSet set = current.getMarkerAPI().getMarkerSet(SET_ID);
            if (set != null) {
                set.deleteMarkerSet();
            }
        }
        DynmapCommonAPIListener.unregister(this);
    }
}
