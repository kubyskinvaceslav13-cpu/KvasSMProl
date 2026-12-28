package ru.kvassmp.rol;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class KvasSMPRolPlugin extends JavaPlugin implements Listener {

    private RoleManager roleManager;
    private double globalPhase = 0.0;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.roleManager = new RoleManager(this);
        Bukkit.getPluginManager().registerEvents(this, this);

        long interval = Math.max(1L, getConfig().getLong("settings.update-interval-ticks", 4L));
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            globalPhase = (globalPhase + 0.03) % 1.0;
            for (Player online : Bukkit.getOnlinePlayers()) {
                refreshPlayer(online);
            }
        }, interval, interval);
    }

    public RoleManager getRoleManager() {
        return roleManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        refreshPlayer(event.getPlayer());
    }

    public void refreshPlayer(Player player) {
        RoleDefinition role = roleManager.resolveRole(player);
        if (role == null) return;

        double phase = (globalPhase * (role.speed() / 0.07)) % 1.0;
        Component tagComp = GradientUtil.animatedGradient(role.tag(), role.colors(), phase);
        Component nickComp = GradientUtil.animatedGradient(player.getName(), role.colors(), (phase + 0.25) % 1.0);
        String space = getConfig().getString("settings.space-after-role", " ");

        // TAB
        Component tabName = tagComp.append(Component.text(space)).append(nickComp);
        player.playerListName(tabName);

        // Над головой игрока (Scoreboard Team)
        updateNametagTeam(player, role, tagComp, phase);
    }

    private void updateNametagTeam(Player player, RoleDefinition role, Component tagComp, double phase) {
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        if (manager == null) return;

        Scoreboard board = manager.getMainScoreboard();
        String teamName = String.format("r%03d_%s", Math.max(0, 999 - role.priority()), role.id());
        if (teamName.length() > 16) teamName = teamName.substring(0, 16);

        Team team = board.getTeam(teamName);
        if (team == null) {
            team = board.registerNewTeam(teamName);
        }

        TextColor nickColor = GradientUtil.phaseColor(role.colors(), phase);
        team.color(NamedTextColor.nearestTo(nickColor));
        team.prefix(tagComp.append(Component.text(" ")));

        if (!team.hasEntry(player.getName())) {
            for (Team other : board.getTeams()) {
                if (other.hasEntry(player.getName())) {
                    other.removeEntry(player.getName());
                }
            }
            team.addEntry(player.getName());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        RoleDefinition role = roleManager.resolveRole(player);
        if (role == null) return;

        double phase = (globalPhase * (role.speed() / 0.07)) % 1.0;
        final Component tagComp = GradientUtil.animatedGradient(role.tag(), role.colors(), phase);
        final Component nickComp = GradientUtil.animatedGradient(player.getName(), role.colors(), (phase + 0.25) % 1.0);
        final String space = getConfig().getString("settings.space-after-role", " ");
        final Component suffixComp = resolvePrefixSuffix(player, phase);

        event.renderer((source, sourceDisplayName, message, viewer) -> {
            Component line = tagComp
                    .append(Component.text(space))
                    .append(nickComp);
            if (suffixComp != null) {
                line = line.append(Component.text(" ")).append(suffixComp);
            }
            return line
                    .append(Component.text(": ", NamedTextColor.GRAY))
                    .append(message);
        });
    }

    private Component resolvePrefixSuffix(Player player, double phase) {
        Plugin prefixPlugin = Bukkit.getPluginManager().getPlugin("KvasSMPPrefix");
        if (prefixPlugin == null || !prefixPlugin.isEnabled()) return null;
        try {
            Method getManager = prefixPlugin.getClass().getMethod("getPrefixManager");
            Object manager = getManager.invoke(prefixPlugin);
            Method getActive = manager.getClass().getMethod("getActivePrefix", UUID.class);
            Object active = getActive.invoke(manager, player.getUniqueId());
            if (active == null) return null;

            String suffix = (String) active.getClass().getMethod("suffix").invoke(active);
            @SuppressWarnings("unchecked")
            List<String> colors = (List<String>) active.getClass().getMethod("colors").invoke(active);
            return GradientUtil.animatedGradient(suffix, colors, (phase + 0.5) % 1.0);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("role")) return false;

        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            sender.sendMessage(Component.text("Доступные привилегии: player, sponsor, admin, helper, srmod", NamedTextColor.AQUA));
            return true;
        }

        if (args[0].equalsIgnoreCase("set") && args.length >= 3) {
            Player target = Bukkit.getPlayerExact(args[1]);
            UUID targetId = target != null ? target.getUniqueId() : Bukkit.getOfflinePlayer(args[1]).getUniqueId();
            String roleId = args[2].toLowerCase(Locale.ROOT);
            if (roleManager.getRole(roleId) == null) {
                sender.sendMessage(Component.text("Привилегия не найдена: " + roleId, NamedTextColor.RED));
                return true;
            }
            roleManager.setOverride(targetId, roleId);
            if (target != null) refreshPlayer(target);
            sender.sendMessage(Component.text("Выдана привилегия " + roleId + " для " + args[1], NamedTextColor.GREEN));
            return true;
        }

        if (args[0].equalsIgnoreCase("clear") && args.length >= 2) {
            Player target = Bukkit.getPlayerExact(args[1]);
            UUID targetId = target != null ? target.getUniqueId() : Bukkit.getOfflinePlayer(args[1]).getUniqueId();
            roleManager.setOverride(targetId, null);
            if (target != null) refreshPlayer(target);
            sender.sendMessage(Component.text("Привилегия сброшена для " + args[1], NamedTextColor.YELLOW));
            return true;
        }

        sender.sendMessage(Component.text("Использование: /role <set|clear|list> [игрок] [id]", NamedTextColor.GRAY));
        return true;
    }
}
