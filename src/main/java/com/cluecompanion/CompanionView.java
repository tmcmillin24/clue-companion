package com.cluecompanion;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class CompanionView
{
    static final int UNKNOWN = -1;
    static final int UNBUILT = 0;
    static final int EMPTY = 1;
    static final int FILLED = 2;
    static final Color GREEN = new Color(0x83c583);
    static final Color YELLOW = new Color(0xe7c15c);
    static final Color RED = new Color(0xe6877c);

    private static final Color MUTED_STATUS = new Color(0xb9ac97);

    final List<ClueRow> clues = new ArrayList<>();
    final List<StashRow> stash = new ArrayList<>();
    final List<RequirementRow> buildMaterials = new ArrayList<>();
    final BufferedImage[] scrolls = new BufferedImage[Tier.ALL.length];
    final BufferedImage[] boxes = new BufferedImage[Tier.ALL.length];
    final BufferedImage[] caskets = new BufferedImage[Tier.ALL.length];
    Set<Integer> buildList = Set.of();
    int watson = UNKNOWN;
    boolean signedIn, bankKnown, inventoryKnown, bankLive, stashLive;
    long bankSeen, stashSeen, depositsSeen;
    int destination = UNKNOWN;

    static final class ClueRow
    {
        int invScrolls, invBoxes, bankScrolls, bankBoxes, deposited;
        int maximum = UNKNOWN;
        boolean known;
        boolean quest, minor, major, mimic;
        final List<String> next = new ArrayList<>();

        int held()
        {
            return invScrolls + invBoxes + bankScrolls + bankBoxes;
        }
    }

    static final class StashRow
    {
        final Catalog.Unit unit;
        final int state;
        final List<RequirementRow> equipment = new ArrayList<>();
        final List<RequirementRow> materials = new ArrayList<>();
        boolean lowLevel;

        StashWork work()
        {
            switch (state)
            {
                case UNBUILT: return StashWork.BUILD;
                case FILLED: return StashWork.FILLED;
                case EMPTY:
                    boolean bank = false;
                    boolean unknown = false;
                    for (RequirementRow req : equipment)
                    {
                        if (req.ownership == Ownership.MISSING) return StashWork.MISSING;
                        bank |= req.ownership == Ownership.IN_BANK;
                        unknown |= req.ownership == Ownership.UNKNOWN;
                    }
                    return unknown ? StashWork.CHECK_BANK : bank ? StashWork.BANK : StashWork.CARRYING;
                default: return StashWork.UNKNOWN;
            }
        }

        StashRow(Catalog.Unit unit, int state)
        {
            this.unit = unit;
            this.state = state;
        }
    }

    enum StashWork
    {
        CARRYING("On you", GREEN),
        BANK("Bank first", YELLOW),
        MISSING("Missing gear", RED),
        CHECK_BANK("Check bank", YELLOW),
        BUILD("Unbuilt", MUTED_STATUS),
        UNKNOWN("Unknown", MUTED_STATUS),
        FILLED("Filled", GREEN);

        final String label;
        final Color color;

        StashWork(String label, Color color)
        {
            this.label = label;
            this.color = color;
        }
    }

    enum Ownership
    {
        ON_YOU("On you", GREEN),
        IN_BANK("In bank", YELLOW),
        MISSING("Missing", RED),
        UNKNOWN("Open your bank", null),
        NONE("", null);

        final String label;
        final Color color;

        Ownership(String label, Color color)
        {
            this.label = label;
            this.color = color;
        }
    }

    static final class RequirementRow
    {
        final String label;
        final Ownership ownership;

        RequirementRow(String label, Ownership ownership)
        {
            this.label = label;
            this.ownership = ownership;
        }
    }
}
