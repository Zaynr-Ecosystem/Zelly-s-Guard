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

import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.BlueMapMap;
import de.bluecolored.bluemap.api.markers.ExtrudeMarker;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import de.bluecolored.bluemap.api.math.Color;
import de.bluecolored.bluemap.api.math.Shape;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import java.util.List;

final class BlueMapLayer implements ClaimMapMarkers.Layer {
    private static final String SET_ID = "zguard-claims";

    private final String label;
    private final Color line;
    private final Color fill;

    BlueMapLayer(String label, int rgb) {
        this.label = label;
        this.line = new Color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 1f);
        this.fill = new Color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 0.25f);
    }

    @Override
    public void update(List<Region> claims) {
        BlueMapAPI api = BlueMapAPI.getInstance().orElse(null);
        if (api == null) {
            return;
        }
        for (BlueMapMap map : api.getMaps()) {
            map.getMarkerSets().remove(SET_ID);
        }
        for (Region region : claims) {
            Cuboid c = (Cuboid) region.shape();
            api.getWorld(c.world()).ifPresent(world -> {
                for (BlueMapMap map : world.getMaps()) {
                    MarkerSet set = map.getMarkerSets().computeIfAbsent(SET_ID, id -> MarkerSet.builder().label(label).build());
                    set.getMarkers().put(region.id().toString(), ExtrudeMarker.builder()
                            .label(ClaimMapMarkers.ownerName(region))
                            .shape(Shape.createRect(c.minX(), c.minZ(), c.maxX() + 1, c.maxZ() + 1), c.minY(), c.maxY() + 1)
                            .lineColor(line)
                            .fillColor(fill)
                            .build());
                }
            });
        }
    }

    @Override
    public void clear() {
        BlueMapAPI.getInstance().ifPresent(api -> api.getMaps().forEach(map -> map.getMarkerSets().remove(SET_ID)));
    }
}
