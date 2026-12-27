package com.cluecompanion;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.util.Filepath;

final class AccountData
{
    private static final Logger LOG = Logger.getLogger(AccountData.class.getName());
    final Map<Integer, Integer> bank = new HashMap<>();
    final Map<Integer, Integer> deposits = new HashMap<>();
    final Map<Integer, Integer> stash = new HashMap<>();
    final Set<Integer> buildList = new LinkedHashSet<>();
    final ArrayList<Drop> drops = new ArrayList<>();
    long bankSeen, stashSeen, depositsSeen;
    int[] stashArguments;
    private final Filepath path;

    private AccountData(Filepath path)
    {
        this.path = path;
    }

    static AccountData load(Filepath directory, long account, String profile)
    {
        if (directory == null)
        {
            return new AccountData(null);
        }
        Filepath path = directory.joinSegment(Long.toUnsignedString(account) + "-" + profile + ".properties");
        AccountData data = new AccountData(path);
        if (!path.isFile())
        {
            return data;
        }
        Properties properties = new Properties();
        try (InputStream in = path.openInputStream())
        {
            properties.load(in);
            data.bankSeen = Long.parseLong(properties.getProperty("bankSeen", "0"));
            data.stashSeen = Long.parseLong(properties.getProperty("stashSeen", "0"));
            data.depositsSeen = Long.parseLong(properties.getProperty("depositsSeen", "0"));
            String stashArguments = properties.getProperty("stashArguments");
            if (stashArguments != null)
            {
                String[] arguments = stashArguments.split(",");
                data.stashArguments = new int[]{Integer.parseInt(arguments[0]), Integer.parseInt(arguments[1]),
                    Integer.parseInt(arguments[2])};
            }
            String plans = properties.getProperty("buildList", "");
            if (!plans.isEmpty())
            {
                for (String id : plans.split(",")) data.buildList.add(Integer.parseInt(id));
            }
            for (String key : properties.stringPropertyNames())
            {
                String value = properties.getProperty(key);
                if (key.startsWith("drop."))
                {
                    Drop drop = Drop.decode(value);
                    if (drop.expires > System.currentTimeMillis())
                    {
                        data.drops.add(drop);
                    }
                }
                else if (key.startsWith("bank.") || key.startsWith("deposit.") || key.startsWith("stash."))
                {
                    int dot = key.indexOf('.');
                    int id = Integer.parseInt(key.substring(dot + 1));
                    int number = Integer.parseInt(value);
                    switch (key.substring(0, dot))
                    {
                        case "bank": data.bank.put(id, number); break;
                        case "deposit": data.deposits.put(id, number); break;
                        case "stash": data.stash.put(id, number); break;
                        default: break;
                    }
                }
            }
            return data;
        }
        catch (IOException | IllegalArgumentException | IndexOutOfBoundsException ex)
        {
            LOG.log(Level.WARNING, "Unable to load Clue Companion account data", ex);
            return new AccountData(path);
        }
    }

    void save()
    {
        if (path == null)
        {
            return;
        }
        Properties properties = new Properties();
        properties.setProperty("bankSeen", Long.toString(bankSeen));
        properties.setProperty("stashSeen", Long.toString(stashSeen));
        properties.setProperty("depositsSeen", Long.toString(depositsSeen));
        if (stashArguments != null)
        {
            properties.setProperty("stashArguments", stashArguments[0] + "," + stashArguments[1] + "," + stashArguments[2]);
        }
        properties.setProperty("buildList", buildList.stream().map(String::valueOf)
            .collect(java.util.stream.Collectors.joining(",")));
        bank.forEach((id, quantity) -> properties.setProperty("bank." + id, quantity.toString()));
        deposits.forEach((id, quantity) -> properties.setProperty("deposit." + id, quantity.toString()));
        stash.forEach((id, state) -> properties.setProperty("stash." + id, state.toString()));
        for (int i = 0; i < drops.size(); i++)
        {
            properties.setProperty("drop." + i, drops.get(i).encode());
        }
        Filepath directory = path.getParent();
        Filepath temporary = null;
        try
        {
            directory.createDirectories();
            temporary = directory.createTempFile("account-", ".tmp");
            try (OutputStream out = temporary.openOutputStream())
            {
                properties.store(out, "Clue Companion");
            }
            try
            {
                temporary.moveTo(path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException ex)
            {
                temporary.moveTo(path, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch (IOException ex)
        {
            LOG.log(Level.WARNING, "Unable to save Clue Companion account data", ex);
        }
        finally
        {
            if (temporary != null)
            {
                try
                {
                    temporary.deleteIfExists();
                }
                catch (IOException ex)
                {
                    LOG.log(Level.FINE, "Unable to remove temporary account data", ex);
                }
            }
        }
    }

    static final class Drop
    {
        final int id, world;
        final WorldPoint point;
        final long expires;
        int quantity;

        Drop(int id, int quantity, int world, WorldPoint point, long expires)
        {
            this.id = id;
            this.quantity = quantity;
            this.world = world;
            this.point = point;
            this.expires = expires;
        }

        String encode()
        {
            return id + "," + quantity + "," + world + "," + point.getX() + "," + point.getY() + ","
                + point.getPlane() + "," + expires;
        }

        static Drop decode(String data)
        {
            String[] values = data.split(",");
            return new Drop(Integer.parseInt(values[0]), Integer.parseInt(values[1]), Integer.parseInt(values[2]),
                new WorldPoint(Integer.parseInt(values[3]), Integer.parseInt(values[4]), Integer.parseInt(values[5])),
                Long.parseLong(values[6]));
        }
    }
}
