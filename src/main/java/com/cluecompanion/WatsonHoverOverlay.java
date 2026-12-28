package com.cluecompanion;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.MenuEntry;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.ui.overlay.components.LayoutableRenderableEntity;

final class WatsonHoverOverlay extends Overlay
{
    private final Client client;
    private final ClueCompanionPlugin plugin;
    private final CompanionConfig config;
    private final TooltipManager tooltips;
    private final RuneLiteConfig runeLiteConfig;

    @Inject
    WatsonHoverOverlay(Client client, ClueCompanionPlugin plugin, CompanionConfig config, TooltipManager tooltips,
                       RuneLiteConfig runeLiteConfig)
    {
        this.client = client;
        this.plugin = plugin;
        this.config = config;
        this.tooltips = tooltips;
        this.runeLiteConfig = runeLiteConfig;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (client.isMenuOpen() || client.isWidgetSelected())
        {
            return null;
        }
        MenuEntry[] entries = client.getMenu().getMenuEntries();
        if (entries.length == 0)
        {
            return null;
        }
        Widget widget = entries[entries.length - 1].getWidget();
        if (widget == null)
        {
            return null;
        }
        int group = widget.getId() >>> 16;
        if (group != InterfaceID.INVENTORY && group != InterfaceID.BANKMAIN
            && group != InterfaceID.BANKSIDE && group != InterfaceID.BANK_DEPOSITBOX)
        {
            return null;
        }
        int item = widget.getItemId();
        Tier tier = plugin.tierOf(item);
        if (tier == null)
        {
            return null;
        }
        if (config.bankedHover() && group != InterfaceID.BANKMAIN)
        {
            int banked = plugin.bankedClues(tier);
            tooltips.add(new Tooltip(banked == CompanionView.UNKNOWN
                ? "Banked: ? — Open your bank"
                : "Banked: " + banked));
        }

        if (!config.hover() || (item == tier.box && !config.hoverBoxes()))
        {
            return null;
        }
        int mask = plugin.watsonMask();
        if (mask == CompanionView.UNKNOWN)
        {
            tooltips.add(new Tooltip("Right-click Watson and Check"));
            return null;
        }
        tooltips.add(new Tooltip(new Squares(mask, runeLiteConfig.overlayBackgroundColor())));
        return null;
    }

    private static final class Squares implements LayoutableRenderableEntity
    {
        private final int mask;
        private final Color background;
        private final Rectangle bounds = new Rectangle();

        Squares(int mask, Color background)
        {
            this.mask = mask;
            this.background = background;
        }

        @Override
        public Rectangle getBounds()
        {
            return bounds;
        }

        @Override
        public void setPreferredLocation(Point position)
        {
            bounds.setLocation(position);
        }

        @Override
        public void setPreferredSize(Dimension dimension)
        {
            // Width and height are sized to the four indicators.
        }

        @Override
        public Dimension render(Graphics2D graphics)
        {
            String label = "Watson";
            int labelWidth = graphics.getFontMetrics().stringWidth(label);
            int height = Math.max(16, graphics.getFontMetrics().getHeight() + 4);
            bounds.setSize(labelWidth + 60, height);
            graphics.setColor(background);
            graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            graphics.setColor(Color.WHITE);
            graphics.drawString(label, bounds.x + 4, bounds.y + 2 + graphics.getFontMetrics().getAscent());
            for (int i = 0; i < Tier.HAND_INS.length; i++)
            {
                graphics.setColor(Tier.HAND_INS[i].color);
                int x = bounds.x + labelWidth + 9 + i * 12;
                int y = bounds.y + (height - 8) / 2;
                if ((mask & (1 << i)) != 0)
                {
                    graphics.fillRect(x, y, 8, 8);
                }
                else
                {
                    graphics.drawRect(x, y, 7, 7);
                }
            }
            return bounds.getSize();
        }
    }
}
