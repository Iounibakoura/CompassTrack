package dev.compasstrack;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class CompassTrackPlugin extends JavaPlugin implements TabExecutor {

    private NamespacedKey targetKey;

    @Override
    public void onEnable() {
        targetKey = new NamespacedKey(this, "tracked_player");
        var cmd = getCommand("compasstrack");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        Bukkit.getScheduler().runTaskTimer(this, this::updateCompasses, 20L, 10L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 3 || !args[0].equalsIgnoreCase("give")) {
            sender.sendMessage(Component.text("Usage: /" + label + " give <player> <target>", NamedTextColor.RED));
            return true;
        }

        Player holder = Bukkit.getPlayerExact(args[1]);
        if (holder == null) {
            sender.sendMessage(Component.text("Player '" + args[1] + "' is not online.", NamedTextColor.RED));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            sender.sendMessage(Component.text("Target '" + args[2] + "' is not online.", NamedTextColor.RED));
            return true;
        }

        ItemStack compass = createTrackerCompass(target);
        var leftover = holder.getInventory().addItem(compass);
        leftover.values().forEach(item -> holder.getWorld().dropItemNaturally(holder.getLocation(), item));

        sender.sendMessage(Component.text("Gave " + holder.getName() + " a compass tracking " + target.getName() + ".", NamedTextColor.GREEN));
        if (!sender.equals(holder)) {
            holder.sendMessage(Component.text("You received a compass tracking " + target.getName() + ".", NamedTextColor.GREEN));
        }
        return true;
    }

    private ItemStack createTrackerCompass(Player target) {
        ItemStack item = new ItemStack(Material.COMPASS);
        CompassMeta meta = (CompassMeta) item.getItemMeta();
        meta.displayName(Component.text("Tracking: " + target.getName(), NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(targetKey, PersistentDataType.STRING, target.getUniqueId().toString());
        meta.setLodestone(target.getLocation());
        meta.setLodestoneTracked(false);
        item.setItemMeta(meta);
        return item;
    }

    private void updateCompasses() {
        for (Player holder : Bukkit.getOnlinePlayers()) {
            ItemStack inHand = holder.getInventory().getItemInMainHand();
            for (ItemStack item : holder.getInventory().getContents()) {
                if (item == null || item.getType() != Material.COMPASS || !(item.getItemMeta() instanceof CompassMeta meta)) {
                    continue;
                }
                String raw = meta.getPersistentDataContainer().get(targetKey, PersistentDataType.STRING);
                if (raw == null) continue;

                UUID uuid;
                try {
                    uuid = UUID.fromString(raw);
                } catch (IllegalArgumentException e) {
                    continue;
                }

                boolean held = item.equals(inHand);
                Player target = Bukkit.getPlayer(uuid);
                if (target == null) {
                    if (held) holder.sendActionBar(Component.text("Target is offline", NamedTextColor.RED));
                    continue;
                }
                if (!target.getWorld().equals(holder.getWorld())) {
                    if (held) holder.sendActionBar(Component.text(target.getName() + " is in another dimension", NamedTextColor.RED));
                    continue;
                }

                meta.setLodestone(target.getLocation());
                meta.setLodestoneTracked(false);
                item.setItemMeta(meta);

                if (held) {
                    int dist = (int) holder.getLocation().distance(target.getLocation());
                    holder.sendActionBar(Component.text("Tracking " + target.getName() + " - " + dist + " blocks", NamedTextColor.AQUA));
                }
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            if ("give".startsWith(args[0].toLowerCase(Locale.ROOT))) out.add("give");
        } else if (args.length == 2 || args.length == 3) {
            String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) out.add(p.getName());
            }
        }
        return out;
    }
}
