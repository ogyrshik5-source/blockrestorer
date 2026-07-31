package ru.myplugin.blockrestorer;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class BlockRestorer extends JavaPlugin implements Listener {

    private List<String> targetRegions;
    private long delayTicks;
    private final List<BlockTask> taskQueue = new ArrayList<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        FileConfiguration config = getConfig();
        
        targetRegions = config.getStringList("regions");
        int delaySeconds = config.getInt("delay-seconds", 600);
        delayTicks = delaySeconds * 20L;

        getServer().getPluginManager().registerEvents(this, this);

        new BukkitRunnable() {
            @Override
            public void run() {
                long currentTime = System.currentTimeMillis();
                Iterator<BlockTask> iterator = taskQueue.iterator();

                while (iterator.hasNext()) {
                    BlockTask task = iterator.next();
                    if (currentTime >= task.getExecutionTime()) {
                        Block block = task.getLocation().getBlock();
                        block.setBlockData(task.getOldData(), false);
                        iterator.remove();
                    }
                }
            }
        }.runTaskTimer(this, 100L, 100L);
    }

    @Override
    public void onDisable() {
        for (BlockTask task : taskQueue) {
            task.getLocation().getBlock().setBlockData(task.getOldData(), false);
        }
        taskQueue.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (isInTargetRegion(block.getLocation())) {
            long executionTime = System.currentTimeMillis() + (delayTicks * 50);
            taskQueue.add(new BlockTask(block.getLocation(), block.getBlockData(), executionTime));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block block = event.getBlock();
        if (isInTargetRegion(block.getLocation())) {
            long executionTime = System.currentTimeMillis() + (delayTicks * 50);
            BlockData airData = Bukkit.createBlockData(Material.AIR);
            taskQueue.add(new BlockTask(block.getLocation(), airData, executionTime));
        }
    }

    private boolean isInTargetRegion(Location loc) {
        if (targetRegions == null || targetRegions.isEmpty()) return false;

        com.sk89q.worldedit.util.Location weLoc = BukkitAdapter.adapt(loc);
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        RegionQuery query = container.createQuery();
        ApplicableRegionSet set = query.getApplicableRegions(weLoc);

        for (ProtectedRegion region : set) {
            if (targetRegions.contains(region.getId())) {
                return true;
            }
        }
        return false;
    }

    private static class BlockTask {
        private final Location location;
        private final BlockData oldData;
        private final long executionTime;

        public BlockTask(Location location, BlockData oldData, long executionTime) {
            this.location = location;
            this.oldData = oldData;
            this.executionTime = executionTime;
        }

        public Location getLocation() { return location; }
        public BlockData getOldData() { return oldData; }
        public long getExecutionTime() { return executionTime; }
    }
            }
