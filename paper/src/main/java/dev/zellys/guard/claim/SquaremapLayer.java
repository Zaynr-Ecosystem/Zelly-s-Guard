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
import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.World;
import xyz.jpenilla.squaremap.api.BukkitAdapter;
import xyz.jpenilla.squaremap.api.Key;
import xyz.jpenilla.squaremap.api.MapWorld;
import xyz.jpenilla.squaremap.api.Point;
import xyz.jpenilla.squaremap.api.SimpleLayerProvider;
import xyz.jpenilla.squaremap.api.SquaremapProvider;
import xyz.jpenilla.squaremap.api.marker.Marker;
import xyz.jpenilla.squaremap.api.marker.MarkerOptions;

final class SquaremapLayer implements ClaimMapMarkers.Layer {
    private static final Key LAYER = Key.of("zguard_claims");

    private final String label;
    private final Color color;
    private final Map<World, SimpleLayerProvider> providers = new HashMap<>();

    SquaremapLayer(String label, int rgb) {
        this.label = label;
        this.color = new Color(rgb);
    }

    @Override
    public void update(List<Region> claims) {
        providers.values().forEach(SimpleLayerProvider::clearMarkers);
        for (Region region : claims) {
            Cuboid c = (Cuboid) region.shape();
            SimpleLayerProvider provider = provider(c.world());
            if (provider == null) {
                continue;
            }
            provider.addMarker(Key.of("claim_" + region.id().toString().replace("-", "_")),
                    Marker.rectangle(Point.of(c.minX(), c.minZ()), Point.of(c.maxX() + 1, c.maxZ() + 1))
                            .markerOptions(MarkerOptions.builder()
                                    .strokeColor(color)
                                    .fillColor(color)
                                    .fillOpacity(0.25)
                                    .hoverTooltip(ClaimMapMarkers.ownerName(region))
                                    .build()));
        }
    }

    private SimpleLayerProvider provider(World world) {
        SimpleLayerProvider existing = providers.get(world);
        if (existing != null) {
            return existing;
        }
        MapWorld mapWorld = SquaremapProvider.get().getWorldIfEnabled(BukkitAdapter.worldIdentifier(world)).orElse(null);
        if (mapWorld == null) {
            return null;
        }
        SimpleLayerProvider provider = SimpleLayerProvider.builder(label).showControls(true).build();
        if (mapWorld.layerRegistry().hasEntry(LAYER)) {
            mapWorld.layerRegistry().unregister(LAYER);
        }
        mapWorld.layerRegistry().register(LAYER, provider);
        providers.put(world, provider);
        return provider;
    }

    @Override
    public void clear() {
        for (World world : providers.keySet()) {
            SquaremapProvider.get().getWorldIfEnabled(BukkitAdapter.worldIdentifier(world)).ifPresent(mapWorld -> {
                if (mapWorld.layerRegistry().hasEntry(LAYER)) {
                    mapWorld.layerRegistry().unregister(LAYER);
                }
            });
        }
        providers.clear();
    }
}
