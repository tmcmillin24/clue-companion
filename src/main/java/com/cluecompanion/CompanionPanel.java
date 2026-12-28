package com.cluecompanion;

import static com.cluecompanion.CompanionView.*;
import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.AsyncBufferedImage;

final class CompanionPanel extends PluginPanel
{
    private static final long serialVersionUID = 1L;
    private static final int JOURNAL_WIDTH = 251;
    private static final int TEXT_SIZE_INCREASE = 2;
    private static final int SMALL_ACTION_SIZE = 24;
    private static final Color BACKGROUND = new Color(0x211f1c);
    private static final Color SURFACE = new Color(0x2c2823);
    private static final Color HEADER = new Color(0x353028);
    private static final Color EDGE = new Color(0x494137);
    private static final Color TEXT = new Color(0xeee4d1);
    private static final Color MUTED = new Color(0xb9ac97);
    private static final Color GOLD = new Color(0xeac479);
    private static final Color SLOT_FREE = new Color(0x87775c);
    private static final Color SLOT_LOCKED = new Color(0x403a32);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MMM d, HH:mm z")
        .withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter FULL_TIME = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm z")
        .withZone(ZoneId.systemDefault());

    private final CompanionConfig config;
    private final ConfigManager manager;
    private final IntConsumer select;
    private final BiConsumer<Integer, Boolean> changeBuildPlan;
    private final JLabel title = label("Clue Companion", GOLD, 15, true);
    private final JPanel content = column(BACKGROUND, 0);
    private final Set<Section> sectionsOpen = EnumSet.of(Section.WATSON, Section.CLUES);
    private final Set<Tier> cluesOpen = EnumSet.noneOf(Tier.class);
    private final Set<Tier> stashTiersOpen = EnumSet.noneOf(Tier.class);
    private final Set<Integer> unitsOpen = new HashSet<>();
    private CompanionView view = new CompanionView();
    private boolean buildListOpen = true;

    CompanionPanel(CompanionConfig config, ConfigManager manager, IntConsumer select,
                   BiConsumer<Integer, Boolean> changeBuildPlan)
    {
        this.config = config;
        this.manager = manager;
        this.select = select;
        this.changeBuildPlan = changeBuildPlan;
        if (manager != null)
        {
            for (Section section : Section.values())
            {
                Boolean saved = manager.getConfiguration(CompanionConfig.GROUP, section.key(), Boolean.class);
                if (saved != null && saved != sectionsOpen.contains(section))
                {
                    toggle(sectionsOpen, section);
                }
            }
        }

        getWrappedPanel().setPreferredSize(new Dimension(JOURNAL_WIDTH + SCROLLBAR_WIDTH, 0));
        getWrappedPanel().setMinimumSize(new Dimension(JOURNAL_WIDTH, 0));
        getScrollPane().getViewport().setBackground(BACKGROUND);
        setBackground(BACKGROUND);
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        JPanel header = new JPanel(new BorderLayout(6, 0));
        header.setOpaque(false);
        title.setIconTextGap(4);
        header.add(title, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
    }

    void setTitleIcon(BufferedImage scroll)
    {
        title.setIcon(sprite(title, scroll, 26, 1f));
    }

    @Override
    public Dimension getPreferredSize()
    {
        return new Dimension(JOURNAL_WIDTH, super.getPreferredSize().height);
    }

    @Override
    public Dimension getMinimumSize()
    {
        return getPreferredSize();
    }

    void showView(CompanionView next)
    {
        view = next;
        rebuild();
    }

    void focusWatson()
    {
        sectionsOpen.add(Section.WATSON);
        rebuild();
        getScrollPane().getViewport().setViewPosition(new Point());
    }

    private void rebuild()
    {
        content.removeAll();
        if (!view.signedIn)
        {
            content.add(line("Log in to read your clue data.", MUTED));
        }
        else
        {
            if (config.watson()) buildWatson();
            if (config.tracker()) buildClues();
            if (config.stash()) buildStash();
        }
        content.revalidate();
        revalidate();
        content.repaint();
    }

    private JPanel section(Section section, String title, String summary)
    {
        boolean open = sectionsOpen.contains(section);
        JPanel frame = column(BACKGROUND, 0);
        frame.add(disclosure(title, GOLD, null, label(summary, MUTED, 11, false), open, true, () -> {
            toggle(sectionsOpen, section);
            if (manager != null)
            {
                manager.setConfiguration(CompanionConfig.GROUP, section.key(), sectionsOpen.contains(section));
            }
        }));
        JPanel body = column(BACKGROUND, 0);
        if (open)
        {
            gap(frame, 4);
            frame.add(body);
        }
        content.add(frame);
        gap(content, 7);
        return open ? body : null;
    }

    private void buildWatson()
    {
        int submitted = view.watson == UNKNOWN ? 0 : Integer.bitCount(view.watson);
        String summary = config.watsonStatus() && view.watson != UNKNOWN
            ? submitted + "/4 submitted" : "";
        JPanel body = section(Section.WATSON, "Watson", summary);
        if (body == null) return;
        if (view.watson == UNKNOWN)
        {
            body.add(note("Right-click Watson and Check", MUTED));
            return;
        }
        if (submitted == 4 && config.reward())
        {
            body.add(masterReward());
            return;
        }
        JPanel tiles = new JPanel(new GridLayout(1, 4, 4, 0));
        tiles.setOpaque(false);
        for (int i = 0; i < Tier.HAND_INS.length; i++)
        {
            Tier tier = Tier.HAND_INS[i];
            boolean submittedTier = (view.watson & (1 << i)) != 0;
            tiles.add(watsonTile(tier, tier == Tier.MEDIUM ? "Med" : tier.name, submittedTier,
                tier.name + (submittedTier ? " submitted" : " needed")));
        }
        fullWidth(tiles);
        body.add(tiles);
    }

    private JPanel masterReward()
    {
        JPanel banner = new JPanel(new BorderLayout(7, 0));
        banner.setBackground(new Color(0x49331f));
        banner.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(0xd0a455)),
            BorderFactory.createEmptyBorder(7, 8, 7, 8)));
        JLabel casket = label("", GOLD, 12, true);
        casket.setIcon(sprite(casket, view.caskets[Tier.MASTER.ordinal()], 34, 1f));
        banner.add(casket, BorderLayout.WEST);
        JPanel text = column(BACKGROUND, 0);
        text.setOpaque(false);
        text.add(label("Redeem your master", GOLD, 15, true));
        ClueRow master = view.clues.get(Tier.MASTER.ordinal());
        boolean full = master.known && master.held() >= master.maximum;
        text.add(label(full ? "Master capacity full" : "Talk to Watson", full ? YELLOW : TEXT, 11, false));
        banner.add(text, BorderLayout.CENTER);
        fullWidth(banner);
        return banner;
    }

    private JPanel watsonTile(Tier tier, String title, boolean filled, String tooltip)
    {
        Color accent = tier.color;
        JPanel tile = column(filled ? new Color(0x363027) : SURFACE, 0);
        tile.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(2, 0, 0, 0, filled ? accent : EDGE),
            BorderFactory.createEmptyBorder(4, 0, 3, 0)));
        JLabel item = label("", accent, 10, false);
        item.setIcon(sprite(item, view.scrolls[tier.ordinal()], 25, filled ? 1f : .47f));
        item.setAlignmentX(Component.CENTER_ALIGNMENT);
        tile.add(item);
        JLabel name = label(title, filled ? accent : MUTED, 10, false);
        name.setAlignmentX(Component.CENTER_ALIGNMENT);
        tile.add(name);
        tile.setToolTipText(tooltip);
        item.setToolTipText(tooltip);
        name.setToolTipText(tooltip);
        tile.getAccessibleContext().setAccessibleName(tooltip);
        return tile;
    }

    private void buildClues()
    {
        String summary = view.bankLive ? "Bank open" : view.bankKnown ? "" : "Bank unread";
        JPanel body = section(Section.CLUES, "Clue tracker", summary);
        if (body == null) return;
        if (!view.bankKnown)
        {
            body.add(note("Open your bank to count held clues.", MUTED));
            gap(body, 4);
        }
        else if (!view.inventoryKnown)
        {
            body.add(note("Waiting for inventory.", MUTED));
            gap(body, 4);
        }
        else if (config.timestamps() && !view.bankLive)
        {
            body.add(timestamp("Bank last seen", view.bankSeen));
            gap(body, 4);
        }

        for (Tier tier : Tier.ALL)
        {
            ClueRow row = view.clues.get(tier.ordinal());
            boolean confirmed = row.known && row.held() <= row.maximum
                && row.invScrolls + row.bankScrolls <= 1;
            boolean open = cluesOpen.contains(tier);
            JComponent count = capacitySummary(row, tier, confirmed);
            body.add(disclosure(tier.name, tier.color, view.scrolls[tier.ordinal()], count, open, false,
                () -> toggle(cluesOpen, tier)));
            if (open)
            {
                JPanel details = detailCard();
                buildClueDetails(details, tier, row, confirmed);
                body.add(details);
            }
            gap(body, 3);
        }
    }

    private JPanel capacitySummary(ClueRow row, Tier tier, boolean confirmed)
    {
        JPanel status = column(SURFACE, 0);
        status.setOpaque(false);
        JLabel count = label((confirmed ? Integer.toString(row.held()) : "?") + "/" + row.maximum,
            confirmed && row.held() == row.maximum ? GOLD : MUTED, 12, true);
        count.setAlignmentX(Component.RIGHT_ALIGNMENT);
        status.add(count);
        if (config.slots())
        {
            JPanel slots = new JPanel(new GridLayout(1, 5, 2, 0));
            slots.setOpaque(false);
            slots.setAlignmentX(Component.RIGHT_ALIGNMENT);
            Dimension size = new Dimension(38, 3);
            slots.setPreferredSize(size);
            slots.setMaximumSize(size);
            for (int i = 0; i < 5; i++)
            {
                JPanel pip = new JPanel();
                pip.setBackground(i >= row.maximum ? SLOT_LOCKED
                    : !confirmed ? EDGE : i < row.held() ? tier.color : SLOT_FREE);
                slots.add(pip);
            }
            status.add(slots);
        }
        return status;
    }

    private void buildClueDetails(JPanel card, Tier tier, ClueRow row, boolean confirmed)
    {
        int i = tier.ordinal();
        if (confirmed && config.scrolls())
        {
            JPanel totals = new JPanel(new GridLayout(1, 2, 4, 0));
            totals.setOpaque(false);
            fullWidth(totals);
            totals.add(itemTotal(view.scrolls[i], row.invScrolls + row.bankScrolls, "scroll"));
            totals.add(itemTotal(view.boxes[i], row.invBoxes + row.bankBoxes, "box"));
            card.add(totals);
        }
        if (row.known && !confirmed)
        {
            card.add(line("Reopen your bank to verify held clues.", YELLOW));
        }
        boolean emptySummary = confirmed && row.held() == 0 && config.collapseEmpty();
        if (config.bank() && !emptySummary)
        {
            if (view.inventoryKnown)
            {
                card.add(line("Inventory  " + quantity(row.invScrolls, "scroll") + " / "
                    + quantity(row.invBoxes, "box"), MUTED));
            }
            if (view.bankKnown)
            {
                card.add(line("Bank  " + quantity(row.bankScrolls, "scroll") + " / "
                    + quantity(row.bankBoxes, "box"), MUTED));
            }
        }
        if (row.deposited > 0)
        {
            String depositInfo = row.deposited + " deposited. Open bank to confirm.";
            JPanel deposit = line(depositInfo, YELLOW);
            if (config.timestamps() && view.depositsSeen != 0)
            {
                deposit.setToolTipText(depositInfo + " " + FULL_TIME.format(Instant.ofEpochMilli(view.depositsSeen)));
            }
            card.add(deposit);
        }
        if (config.upgrades())
        {
            gap(card, 6);
            JPanel capacity = column(HEADER, 6);
            capacity.add(valueRow("Capacity upgrades", GOLD, row.maximum + " max", GOLD));
            gap(capacity, 4);
            capacity.add(valueRow(row.quest ? "Quest base" : "Starting capacity", TEXT, row.quest ? "2" : "1", MUTED));
            if (row.quest)
            {
                capacity.add(valueRow("Minor case", TEXT, row.minor ? "+1" : "Locked", row.minor ? GREEN : MUTED));
                capacity.add(valueRow("Major case", TEXT, row.major ? "+1" : "Locked", row.major ? GREEN : MUTED));
                capacity.add(valueRow("Mimic case", TEXT, row.mimic ? "+1" : "Locked", row.mimic ? GREEN : MUTED));
            }
            gap(capacity, 4);
            if (row.next.isEmpty())
            {
                capacity.add(line("Maximum capacity unlocked", GREEN));
            }
            else
            {
                for (String item : row.next) capacity.add(line(item, MUTED));
            }
            card.add(capacity);
        }
    }

    private static JPanel valueRow(String title, Color titleColor, String value, Color valueColor)
    {
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.setOpaque(false);
        row.add(label(title, titleColor, 12, false), BorderLayout.CENTER);
        row.add(label(value, valueColor, 11, true), BorderLayout.EAST);
        fullWidth(row);
        return row;
    }

    private static JLabel itemTotal(BufferedImage image, int count, String noun)
    {
        JLabel label = label(quantity(count, noun), TEXT, 11, true);
        label.setIcon(sprite(label, image, 20, 1f));
        label.setIconTextGap(2);
        return label;
    }

    private static String quantity(int count, String noun)
    {
        return count + " " + noun + (count == 1 ? "" : noun.equals("box") ? "es" : "s");
    }

    private void buildStash()
    {
        int filled = 0;
        int unknown = 0;
        for (StashRow row : view.stash)
        {
            if (row.state == FILLED) filled++;
            if (row.state == UNKNOWN) unknown++;
        }
        boolean showBuildList = config.buildList();
        String summary = showBuildList && !view.buildList.isEmpty() ? view.buildList.size() + " to build"
            : unknown > 0 ? "Chart unread" : filled + "/" + view.stash.size() + " filled";
        JPanel body = section(Section.STASH, "STASH units", summary);
        if (body == null) return;
        if (unknown > 0)
        {
            body.add(note("Open the STASH chart or Watson's board.", MUTED));
        }
        if (view.stashSeen != 0 && config.timestamps() && !view.stashLive)
        {
            body.add(timestamp("STASH last seen", view.stashSeen));
        }
        if (view.destination != UNKNOWN)
        {
            JButton clear = smallAction("Clear marker", JournalIcon.PIN, "Clear STASH navigation");
            clear.addActionListener(event -> select.accept(view.destination));
            body.add(clear);
        }
        if (showBuildList)
        {
            buildPlans(body);
            gap(body, 4);
        }
        for (Tier tier : Tier.ALL)
        {
            buildStashTier(body, tier);
        }
    }

    private void buildPlans(JPanel body)
    {
        body.add(disclosure("Build list", GOLD, null, label(Integer.toString(view.buildList.size()), MUTED, 11, false),
            buildListOpen, true, () -> buildListOpen = !buildListOpen));
        if (!buildListOpen) return;
        JPanel list = detailCard();
        if (view.buildList.isEmpty())
        {
            list.add(line("Open an unbuilt unit and check Add to build list.", MUTED));
        }
        if (!view.buildMaterials.isEmpty())
        {
            JPanel totals = column(HEADER, 6);
            totals.add(label("Total materials", GOLD, 12, true));
            gap(totals, 4);
            for (RequirementRow req : view.buildMaterials) totals.add(requirement(req));
            list.add(totals);
            gap(list, 7);
        }
        for (StashRow row : view.stash)
        {
            if (!view.buildList.contains(row.unit.id())) continue;
            list.add(buildPlanCard(row));
            gap(list, 6);
        }
        body.add(list);
    }

    private JPanel buildPlanCard(StashRow row)
    {
        int id = row.unit.id();
        boolean marked = id == view.destination;
        JPanel plan = column(BACKGROUND, 0);
        plan.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(marked ? GOLD : EDGE),
            BorderFactory.createEmptyBorder(5, 6, 6, 6)));

        JPanel header = new JPanel(new BorderLayout(5, 0));
        header.setOpaque(false);
        header.add(wrapped(row.unit.location, TEXT, 142, true), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
        actions.setOpaque(false);
        actions.add(locateButton(id, true));
        JButton remove = smallAction("", JournalIcon.REMOVE, "Remove " + row.unit.location + " from build list");
        remove.addActionListener(event -> changeBuildPlan.accept(id, false));
        actions.add(remove);
        header.add(actions, BorderLayout.EAST);
        fullWidth(header);
        plan.add(header);

        plan.add(valueRow(row.unit.tier.name, row.unit.tier.color, "Construction " + row.unit.tier.level,
            row.lowLevel ? RED : MUTED));
        if (config.items() && !row.equipment.isEmpty())
        {
            gap(plan, 5);
            plan.add(label("Fill gear", GOLD, 11, true));
            gap(plan, 2);
            for (RequirementRow req : row.equipment) plan.add(requirement(req));
        }
        return plan;
    }

    private void buildStashTier(JPanel parent, Tier tier)
    {
        List<StashRow> rows = new ArrayList<>();
        int total = 0, filled = 0;
        boolean incomplete = false;
        for (StashRow row : view.stash)
        {
            if (row.unit.tier != tier) continue;
            total++;
            if (row.state == FILLED) filled++;
            incomplete |= row.state == UNKNOWN;
            if (show(row)) rows.add(row);
        }
        String count = incomplete ? total + " units" : filled + "/" + total + " filled";
        rows.sort(Comparator.comparing(StashRow::work));
        boolean open = stashTiersOpen.contains(tier);
        parent.add(disclosure(tier.name, tier.color, view.caskets[tier.ordinal()], label(count, MUTED, 11, false),
            open, false, () -> toggle(stashTiersOpen, tier)));
        if (open)
        {
            JPanel list = detailCard();
            for (StashRow row : rows) buildUnit(list, row);
            parent.add(list);
        }
        gap(parent, 3);
    }

    private boolean show(StashRow row)
    {
        if (row.unit.id() == view.destination) return true;
        switch (row.state)
        {
            case UNBUILT: return config.unbuilt();
            case EMPTY: return config.empty();
            case FILLED: return config.filled();
            default: return config.unknown();
        }
    }

    private void buildUnit(JPanel list, StashRow row)
    {
        int id = row.unit.id();
        boolean active = id == view.destination;
        boolean open = unitsOpen.contains(id);
        JLabel status = unitStatus(row, active);
        int titleWidth = Math.min(145, JOURNAL_WIDTH - 67 - status.getPreferredSize().width);
        JPanel title = wrapped(row.unit.location, active ? GOLD : TEXT, titleWidth);
        JButton toggle = disclosure(row.unit.location, title, status, open, false,
            () -> toggle(unitsOpen, id));
        toggle.setToolTipText(row.unit.clue.getLocationName());
        list.add(toggle);
        if (open)
        {
            JPanel details = detailCard();
            if (row.state == UNBUILT)
            {
                details.add(line("Construction " + row.unit.tier.level + (row.lowLevel ? " required" : ""),
                    row.lowLevel ? RED : MUTED));
            }
            if (config.items())
            {
                for (RequirementRow req : row.equipment) details.add(requirement(req));
            }
            if (config.materials())
            {
                for (RequirementRow req : row.materials) details.add(requirement(req));
            }
            if (row.state == UNBUILT && config.buildList())
            {
                JCheckBox plan = new JCheckBox("Add to build list", view.buildList.contains(id));
                plan.setOpaque(false);
                plan.setFont(plan.getFont().deriveFont(13f));
                plan.setForeground(TEXT);
                plan.setAlignmentX(Component.LEFT_ALIGNMENT);
                plan.addActionListener(event -> {
                    if (plan.isSelected()) buildListOpen = true;
                    changeBuildPlan.accept(id, plan.isSelected());
                });
                details.add(plan);
            }
            if (active || row.state == EMPTY || row.state == UNBUILT)
            {
                details.add(locateButton(id, false));
            }
            list.add(details);
        }
        gap(list, 3);
    }

    private JButton locateButton(int id, boolean iconOnly)
    {
        boolean marked = id == view.destination;
        String name = marked ? "Clear STASH marker" : "Locate STASH unit";
        JButton button = smallAction(iconOnly ? "" : marked ? "Clear marker" : "Locate", JournalIcon.PIN, name);
        button.setForeground(marked ? GOLD : TEXT);
        button.addActionListener(event -> select.accept(id));
        return button;
    }

    private static JLabel unitStatus(StashRow row, boolean active)
    {
        if (active) return label("Marked", GOLD, 10, false);
        StashWork work = row.work();
        JLabel status = label(work.label, work.color, 10, false);
        if (work == StashWork.FILLED) status.setIcon(JournalIcon.CHECK);
        return status;
    }

    private JPanel requirement(RequirementRow req)
    {
        if (!config.ownership() || req.ownership == Ownership.NONE)
        {
            return line(req.label, TEXT);
        }
        return line(req.label + " - " + req.ownership.label, req.ownership.color == null ? MUTED : req.ownership.color);
    }

    private JButton disclosure(String title, Color color, BufferedImage item, JComponent summary,
                               boolean open, boolean heading, Runnable onToggle)
    {
        JLabel text = label(title, color, heading ? 13 : 12, true);
        if (item != null)
        {
            text.setIcon(sprite(text, item, 25, 1f));
            text.setIconTextGap(3);
        }
        return disclosure(title, text, summary, open, heading, onToggle);
    }

    private JButton disclosure(String title, JComponent text, JComponent summary,
                               boolean open, boolean heading, Runnable onToggle)
    {
        JButton button = action("");
        button.setBackground(heading ? HEADER : SURFACE);
        button.setLayout(new BorderLayout(5, 0));
        button.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(EDGE), BorderFactory.createEmptyBorder(4, 5, 4, 5)));
        button.add(text, BorderLayout.CENTER);
        JPanel end = new JPanel(new BorderLayout(4, 0));
        end.setOpaque(false);
        if (summary != null) end.add(summary, BorderLayout.CENTER);
        JLabel chevron = label("", MUTED, 11, false);
        chevron.setIcon(open ? JournalIcon.OPEN : JournalIcon.CLOSED);
        end.add(chevron, BorderLayout.EAST);
        button.add(end, BorderLayout.EAST);
        button.getAccessibleContext().setAccessibleName((open ? "Collapse " : "Expand ") + title);
        fullWidth(button);
        button.addActionListener(event -> {
            onToggle.run();
            rebuild();
        });
        return button;
    }

    private static JPanel detailCard()
    {
        JPanel panel = column(SURFACE, 6);
        panel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 1, 1, 1, EDGE),
            BorderFactory.createEmptyBorder(5, 6, 5, 6)));
        return panel;
    }

    private static JPanel note(String message, Color color)
    {
        JPanel label = line(message, color);
        label.setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));
        return label;
    }

    private static JPanel timestamp(String source, long time)
    {
        Instant instant = Instant.ofEpochMilli(time);
        JPanel label = note(source + " " + TIME.format(instant), MUTED);
        label.setToolTipText(source + " " + FULL_TIME.format(instant));
        return label;
    }

    private static JPanel column(Color color, int padding)
    {
        JPanel panel = new JPanel()
        {
            @Override
            public Dimension getMinimumSize()
            {
                return new Dimension(super.getMinimumSize().width, getPreferredSize().height);
            }

            @Override
            public Dimension getMaximumSize()
            {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(color);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
        return panel;
    }

    private static void gap(JPanel panel, int size)
    {
        panel.add(Box.createVerticalStrut(size));
    }

    private static JPanel line(String value, Color color)
    {
        return wrapped(value, color, 192);
    }

    private static JPanel wrapped(String value, Color color, int width)
    {
        return wrapped(value, color, width, false);
    }

    private static JPanel wrapped(String value, Color color, int width, boolean bold)
    {
        JPanel block = column(BACKGROUND, 0);
        block.setOpaque(false);
        block.getAccessibleContext().setAccessibleName(value);
        JLabel first = label("", color, 11, bold);
        FontMetrics font = first.getFontMetrics(first.getFont());
        StringBuilder current = new StringBuilder();
        int lineWidth = 0;
        int space = font.charWidth(' ');
        block.add(first);
        JLabel line = first;
        for (String word : value.split(" "))
        {
            int wordWidth = font.stringWidth(word);
            if (lineWidth != 0 && lineWidth + space + wordWidth > width)
            {
                line.setText(current.toString());
                line = label("", color, 11, bold);
                block.add(line);
                current.setLength(0);
                lineWidth = 0;
            }
            if (lineWidth != 0)
            {
                current.append(' ');
                lineWidth += space;
            }
            current.append(word);
            lineWidth += wordWidth;
        }
        line.setText(current.toString());
        return block;
    }

    private static JLabel label(String value, Color color, int size, boolean bold)
    {
        JLabel label = new JLabel(value);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        label.setForeground(color);
        label.setFont(label.getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, (float) (size + TEXT_SIZE_INCREASE)));
        return label;
    }

    private static JButton action(String text)
    {
        JButton button = new JButton(text);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setForeground(TEXT);
        button.setBackground(HEADER);
        return button;
    }

    private static JButton smallAction(String text, JournalIcon icon, String description)
    {
        JButton button = action(text);
        button.setIcon(icon);
        button.setFont(button.getFont().deriveFont(Font.PLAIN, 13f));
        button.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(EDGE), BorderFactory.createEmptyBorder(3, 4, 3, 4)));
        if (text.isEmpty())
        {
            button.setPreferredSize(new Dimension(SMALL_ACTION_SIZE, SMALL_ACTION_SIZE));
        }
        button.setToolTipText(description);
        button.getAccessibleContext().setAccessibleName(description);
        return button;
    }

    private static void fullWidth(JComponent component)
    {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
    }

    private static Icon sprite(JComponent owner, BufferedImage image, int size, float opacity)
    {
        if (image instanceof AsyncBufferedImage)
        {
            ((AsyncBufferedImage) image).onLoaded(() -> SwingUtilities.invokeLater(owner::repaint));
        }
        return new Icon()
        {
            @Override
            public void paintIcon(Component component, Graphics graphics, int x, int y)
            {
                if (image == null) return;
                Graphics2D g = (Graphics2D) graphics.create();
                try
                {
                    g.setComposite(AlphaComposite.SrcOver.derive(opacity));
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    int width = image.getWidth();
                    int height = image.getHeight();
                    double scale = Math.min((double) size / width, (double) size / height);
                    int w = (int) Math.round(width * scale);
                    int h = (int) Math.round(height * scale);
                    g.drawImage(image, x + (size - w) / 2, y + (size - h) / 2, w, h, component);
                }
                finally
                {
                    g.dispose();
                }
            }

            @Override public int getIconWidth() { return size; }

            @Override public int getIconHeight() { return size; }
        };
    }

    private static <T> void toggle(Set<T> set, T value)
    {
        if (!set.add(value)) set.remove(value);
    }

    private enum Section
    {
        WATSON, CLUES, STASH;

        String key()
        {
            return "panelOpen" + name();
        }
    }
}
