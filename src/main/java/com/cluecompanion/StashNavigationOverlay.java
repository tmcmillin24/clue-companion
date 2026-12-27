package com.cluecompanion;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;

final class StashNavigationOverlay extends Overlay
{
    private final Client client;
    private final ClueCompanionPlugin plugin;
    private final CompanionConfig config;
    private final ModelOutlineRenderer outlines;

    @Inject
    StashNavigationOverlay(Client client, ClueCompanionPlugin plugin, CompanionConfig config,
                           ModelOutlineRenderer outlines)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        this.outlines = outlines;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        Catalog.Unit target = plugin.target();
        Player player = client.getLocalPlayer();
        if (target == null || player == null || (!config.minimap() && !config.highlight()))
        {
            return null;
        }
        WorldView view = player.getWorldView();
        WorldPoint here = player.getWorldLocation();
        WorldPoint nearest = null;
        int closest = Integer.MAX_VALUE;
        for (WorldPoint world : target.stash.getWorldPoints())
        {
            for (WorldPoint point : WorldPoint.toLocalInstance(view, world))
            {
                int distance = point.distanceTo(here);
                if (distance < closest)
                {
                    closest = distance;
                    nearest = point;
                }
            }
        }
        if (nearest == null)
        {
            return null;
        }
        LocalPoint local = LocalPoint.fromWorld(view, nearest);
        if (local == null)
        {
            return null;
        }
        if (config.minimap())
        {
            Point minimap = Perspective.localToMinimap(client, local);
            BufferedImage casket = plugin.sprite(target.tier);
            if (minimap != null && casket != null)
            {
                graphics.drawImage(casket, minimap.getX() - 9, minimap.getY() - 9, 18, 18, null);
            }
        }
        if (config.highlight() && closest <= config.distance())
        {
            highlight(view, local, target);
            if (config.locationLabel())
            {
                Point label = Perspective.getCanvasTextLocation(client, graphics, local, target.tier.name + " STASH", 32);
                if (label != null)
                {
                    graphics.setColor(target.tier.color);
                    graphics.drawString(target.tier.name + " STASH", label.getX(), label.getY());
                }
            }
        }
        return null;
    }

    private void highlight(WorldView view, LocalPoint location, Catalog.Unit target)
    {
        Tile[][] tiles = view.getScene().getTiles()[view.getPlane()];
        int sceneX = location.getSceneX();
        int sceneY = location.getSceneY();
        int objectId = target.id();
        int[] variants = client.getObjectDefinition(objectId).getImpostorIds();
        for (int x = Math.max(0, sceneX - 1); x <= Math.min(tiles.length - 1, sceneX + 1); x++)
        {
            for (int y = Math.max(0, sceneY - 1); y <= Math.min(tiles[x].length - 1, sceneY + 1); y++)
            {
                Tile tile = tiles[x][y];
                if (tile != null && (outline(tile.getWallObject(), target, variants)
                    || outline(tile.getGroundObject(), target, variants) || outline(tile.getDecorativeObject(), target, variants)))
                {
                    return;
                }
                if (tile != null)
                {
                    for (TileObject object : tile.getGameObjects())
                    {
                        if (outline(object, target, variants)) return;
                    }
                }
            }
        }
    }

    private boolean outline(TileObject object, Catalog.Unit target, int[] variants)
    {
        if (object == null || (object.getId() != target.id()
            && (variants == null || Arrays.stream(variants).noneMatch(id -> id == object.getId()))))
        {
            return false;
        }
        outlines.drawOutline(object, 2, target.tier.color, 1);
        return true;
    }
}
