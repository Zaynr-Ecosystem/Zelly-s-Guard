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
package dev.zellys.guard.region;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Location;

public class SpatialIndex {
    private final List<Region> regions = new CopyOnWriteArrayList<>();

    public List<Region> getIntersecting(Location loc) {
        List<Region> result = new ArrayList<>();
        for (Region r : regions) {
            if (!(r.shape() instanceof GlobalRegion) && r.shape().contains(loc)) {
                result.add(r);
            }
        }
        return result;
    }

    public void add(Region r) {
        regions.add(r);
    }

    public void remove(Region r) {
        regions.remove(r);
    }
}