package com.cluecompanion;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import javax.swing.Icon;

enum JournalIcon implements Icon
{
    CLOSED, OPEN, CHECK, PIN, REMOVE;

    @Override
    public int getIconWidth()
    {
        return 14;
    }

    @Override
    public int getIconHeight()
    {
        return 14;
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y)
    {
        Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            g.translate(x, y);
            g.setColor(component.getForeground());
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (this)
            {
                case CLOSED: path(g, 5, 3, 9, 7, 5, 11); break;
                case OPEN: path(g, 3, 5, 7, 9, 11, 5); break;
                case CHECK: path(g, 3, 7, 6, 10, 11, 4); break;
                case PIN: paintPin(g); break;
                case REMOVE:
                    g.drawLine(4, 4, 10, 10);
                    g.drawLine(10, 4, 4, 10);
                    break;
            }
        }
        finally
        {
            g.dispose();
        }
    }

    private static void paintPin(Graphics2D g)
    {
        Path2D pin = new Path2D.Double();
        pin.moveTo(7, 12);
        pin.curveTo(5.5, 10, 3, 7.7, 3, 5.5);
        pin.curveTo(3, 1, 11, 1, 11, 5.5);
        pin.curveTo(11, 7.7, 8.5, 10, 7, 12);
        pin.closePath();
        g.draw(pin);
        g.fill(new Ellipse2D.Double(6, 4.4, 2, 2));
    }

    private static void path(Graphics2D g, int x0, int y0, int x1, int y1, int x2, int y2)
    {
        Path2D path = new Path2D.Double();
        path.moveTo(x0, y0);
        path.lineTo(x1, y1);
        path.lineTo(x2, y2);
        g.draw(path);
    }
}
