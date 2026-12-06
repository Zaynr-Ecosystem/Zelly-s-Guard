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

import org.bukkit.Location;
import java.util.UUID;

public class ClaimSession {
    private final UUID playerId;
    private Location firstPoint;
    private Location secondPoint;
    private long lastInteractTime;
    private dev.zellys.guard.region.Region resizing;
    private Location resizeAnchor;
    private boolean subdivide;
    private UUID selectedClaim;

    public ClaimSession(UUID playerId) {
        this.playerId = playerId;
        this.lastInteractTime = System.currentTimeMillis();
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public Location getFirstPoint() {
        return firstPoint;
    }

    public void setFirstPoint(Location firstPoint) {
        this.firstPoint = firstPoint;
        this.lastInteractTime = System.currentTimeMillis();
    }

    public Location getSecondPoint() {
        return secondPoint;
    }

    public void setSecondPoint(Location secondPoint) {
        this.secondPoint = secondPoint;
        this.lastInteractTime = System.currentTimeMillis();
    }

    public void reset() {
        this.firstPoint = null;
        this.secondPoint = null;
    }
    
    public dev.zellys.guard.region.Region getResizing() {
        return resizing;
    }

    public Location getResizeAnchor() {
        return resizeAnchor;
    }

    public void startResize(dev.zellys.guard.region.Region claim, Location anchor) {
        this.resizing = claim;
        this.resizeAnchor = anchor;
    }

    public void stopResize() {
        this.resizing = null;
        this.resizeAnchor = null;
    }

    public boolean isSubdivide() {
        return subdivide;
    }

    public void setSubdivide(boolean subdivide) {
        this.subdivide = subdivide;
    }

    public UUID getSelectedClaim() {
        return selectedClaim;
    }

    public void setSelectedClaim(UUID selectedClaim) {
        this.selectedClaim = selectedClaim;
    }

    private UUID menuClaim;

    public UUID getMenuClaim() {
        return menuClaim;
    }

    public void setMenuClaim(UUID menuClaim) {
        this.menuClaim = menuClaim;
    }

    private static final long REPEAT_MS = 600L;
    private String lastClick;
    private long lastClickTime;
    private boolean reminding;

    /** A held button repeats the same interaction every few ticks; only the first one counts. */
    public boolean repeated(String click, long now) {
        boolean repeat = click.equals(lastClick) && now - lastClickTime < REPEAT_MS;
        lastClick = click;
        lastClickTime = now;
        return repeat;
    }

    public boolean isSelecting() {
        return firstPoint != null || resizing != null || subdivide;
    }

    public boolean isReminding() {
        return reminding;
    }

    public void setReminding(boolean reminding) {
        this.reminding = reminding;
    }

    public long getLastInteractTime() {
        return lastInteractTime;
    }
}
