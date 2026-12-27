package com.cluecompanion;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.cluescrolls.clues.EmoteClue;
import net.runelite.client.plugins.cluescrolls.clues.emote.STASHUnit;

final class Catalog
{
    final Map<Integer, Tier> clueItems = new HashMap<>();
    final List<Unit> units = new ArrayList<>();

    Catalog()
    {
        read("scroll-ids.tsv", row -> {
            Tier tier = Tier.valueOf(row[0]);
            clueItems.put(tier.box, tier);
            for (String id : row[1].split(","))
            {
                clueItems.put(Integer.parseInt(id), tier);
            }
        });
        Map<STASHUnit, String[]> keys = new HashMap<>();
        read("stash-keys.tsv", row -> keys.put(STASHUnit.valueOf(row[0]), row));
        for (STASHUnit unit : STASHUnit.values())
        {
            String[] row = keys.get(unit);
            if (row == null)
            {
                throw new IllegalStateException("Update the catalog for " + unit.name());
            }
            EmoteClue clue = EmoteClue.forText(row[2]);
            if (clue == null || clue.getStashUnit() != unit)
            {
                throw new IllegalStateException("Update the clue lookup for " + unit.name());
            }
            units.add(new Unit(unit, Tier.valueOf(row[1]), clue));
        }
    }

    private static void read(String name, Consumer<String[]> readRow)
    {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
            Objects.requireNonNull(Catalog.class.getResourceAsStream(name), name), StandardCharsets.UTF_8)))
        {
            String line;
            while ((line = reader.readLine()) != null)
            {
                readRow.accept(line.split("\t", 3));
            }
        }
        catch (IOException ex)
        {
            throw new IllegalStateException("Unable to read " + name, ex);
        }
    }

    int[][] counts(Map<Integer, Integer> items)
    {
        int[][] counts = new int[Tier.ALL.length][2];
        items.forEach((id, quantity) -> {
            Tier tier = clueItems.get(id);
            if (tier != null)
            {
                counts[tier.ordinal()][id == tier.box ? 1 : 0] += quantity;
            }
        });
        return counts;
    }

    static final class Unit
    {
        final STASHUnit stash;
        final Tier tier;
        final EmoteClue clue;
        final String location;

        Unit(STASHUnit stash, Tier tier, EmoteClue clue)
        {
            this.stash = stash;
            this.tier = tier;
            this.clue = clue;
            String name = stash.name().replaceFirst("^_", "").replaceFirst("_\\d+$", "").replace('_', ' ');
            this.location = name.charAt(0) + name.substring(1).toLowerCase(java.util.Locale.ROOT);
        }

        int id()
        {
            return stash.getObjectId();
        }

        WorldPoint mapPoint()
        {
            return stash.getWorldPoints()[0];
        }
    }
}
