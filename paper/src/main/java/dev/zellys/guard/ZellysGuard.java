/*
 * Copyright (c) 2026 Zar
 *
 * This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
 *
 * Zelly's Guard is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version. It is distributed WITHOUT ANY
 * WARRANTY. See the LICENSE file at the root of this repository.
 */
package dev.zellys.guard;

import dev.zellys.guard.common.boot.BootReport;
import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.common.storage.Migration;
import dev.zellys.guard.common.translation.LangFiles;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.config.CoreSchema;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.guard.module.ModuleRegistry;
import dev.zellys.guard.api.GuardApi;
import dev.zellys.guard.api.GuardApiImpl;
import dev.zellys.guard.link.IntegrationsModule;
import dev.zellys.guard.debug.DebugModule;
import dev.zellys.guard.storage.Database;
import dev.zellys.guard.world.WorldProfileService;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import dev.zellys.guard.region.RegionsModule;
import dev.zellys.guard.claim.ClaimModule;
import dev.zellys.guard.stones.StonesModule;
import dev.zellys.guard.blacklist.BlacklistModule;
import dev.zellys.guard.logging.LoggingModule;
import dev.zellys.guard.combat.CombatModule;
import dev.zellys.guard.pvp.PvPModule;
import dev.zellys.guard.graves.GravesModule;
import dev.zellys.guard.antixray.AntiXrayModule;

import org.bukkit.plugin.java.JavaPlugin;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import dev.zellys.guard.command.GuardCommand;
import dev.zellys.guard.Permissions;

public final class ZellysGuard extends JavaPlugin {
    private Translator translator;
    private ConfigSchema schema;
    private ConfigFiles configFiles;
    private GuardConfig guardConfig;
    private dev.zellys.guard.storage.FileLog fileLog;
    private Database database;
    private ModuleRegistry modules;
    private GuardCommand guardCommand;
    private LoggingModule loggingModule;
    private WorldProfileService worldProfileService;
    private dev.zellys.guard.config.AutoReloadService autoReloadService;
    private final List<Migration> migrations = new ArrayList<>();

    @Override
    public void onEnable() {
        guardCommand = new GuardCommand(this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, e -> e.registrar().register("zg", "Zelly's Guard", List.of(), guardCommand));

        dev.zellys.guard.storage.Dirs.ensure(getDataFolder());
        Path legacyBackup = null;
        java.io.IOException layoutFailure = null;
        try {
            legacyBackup = dev.zellys.guard.storage.DataLayout.migrate(getDataFolder().toPath());
        } catch (java.io.IOException e) {
            layoutFailure = e;
        }
        Path groupedBackup = dev.zellys.guard.config.ModuleLayout.migrate(getDataFolder().toPath(), getLogger()::info, getLogger()::warning);

        schema = new ConfigSchema();
        Permissions.registerAll(getServer().getPluginManager());
        CoreSchema.register(schema);
        dev.zellys.guard.stones.StoneSchema.register(schema);
        dev.zellys.guard.blacklist.BlacklistSchema.register(schema);
        
        Path langDir = getDataFolder().toPath().resolve("lang");
        Translator bootTranslator = new Translator(langDir, "en", "?");
        if (layoutFailure != null) {
            getLogger().warning(bootTranslator.get(TranslationKey.CONSOLE_LAYOUT_MIGRATION_FAILED, layoutFailure.getMessage()));
        }
        
        configFiles = new ConfigFiles(getDataFolder().toPath(), schema, getLogger()::warning, getLogger()::info, bootTranslator);
        configFiles.mergeAll();
        dev.zellys.guard.config.RecommendedService.applyOnStart(this);
        guardConfig = GuardConfig.load(configFiles);
        dev.zellys.guard.text.Messages.configure(guardConfig);
        dev.zellys.guard.dialog.GuardDialogStyles.configure(guardConfig);
        applyDelivery();
        fileLog = new dev.zellys.guard.storage.FileLog(getDataFolder().toPath(), () -> guardConfig.logsDebug());
        dev.zellys.guard.storage.DataLayout.pruneBackups(getDataFolder().toPath(), guardConfig.backupsKeep());
        if (groupedBackup != null) fileLog.info(bootTranslator.get(TranslationKey.CONSOLE_FOLDERS_GROUPED, getDataFolder().toPath().relativize(groupedBackup)));
        if (legacyBackup != null) fileLog.info(bootTranslator.get(TranslationKey.CONSOLE_LEGACY_MOVED, getDataFolder().toPath().relativize(legacyBackup)));
        
        if (!langDir.resolve("lang.yml").toFile().exists()) {
            saveResource("lang/lang.yml", false);
        }
        List<String> enabledBundledCodes = new ArrayList<>();
        org.bukkit.configuration.file.YamlConfiguration langCfg = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(langDir.resolve("lang.yml").toFile());
        org.bukkit.configuration.ConfigurationSection langs = langCfg.getConfigurationSection("languages");
        if (langs != null) {
            for (String key : langs.getKeys(false)) {
                if (langs.getBoolean(key)) enabledBundledCodes.add(key);
            }
        }
        
        LangFiles.sync(langDir, enabledBundledCodes, guardConfig.replaceTranslations());
        
        translator = new Translator(langDir, dev.zellys.guard.link.NexusLink.language(this, guardConfig, langDir), guardConfig.fallbackString());
        
        modules = new ModuleRegistry(getLogger()::warning, translator);
        IntegrationsModule integrationsModule = new IntegrationsModule(this);
        modules.add(integrationsModule, guardConfig.module("integrations"));
        modules.add(new DebugModule(this), guardConfig.module("debug"));
        modules.add(new dev.zellys.guard.update.UpdaterModule(this), guardConfig.module("updater"));

        RegionsModule regionsModule = new RegionsModule(this);
        modules.add(regionsModule, guardConfig.module("regions"));
        modules.add(new ClaimModule(this, regionsModule), guardConfig.module("claims"));
        modules.add(new StonesModule(this, regionsModule), guardConfig.module("stones"));
        modules.add(new BlacklistModule(this), guardConfig.module("blacklist"));
        loggingModule = new LoggingModule(this);
        modules.add(loggingModule, guardConfig.module("logging"));
        modules.add(new CombatModule(this), guardConfig.module("combat"));
        modules.add(new PvPModule(this), guardConfig.module("pvp"));
        modules.add(new GravesModule(this), guardConfig.module("graves"));
        modules.add(new AntiXrayModule(this), guardConfig.module("antixray"));

        addMigrations(dev.zellys.guard.region.RegionsSchema.migrations());
        addMigrations(dev.zellys.guard.logging.LoggingSchema.migrations());
        addMigrations(dev.zellys.guard.claim.ClaimSchema.migrations());
        database = new Database(this, guardConfig.database(), translator);
        database.start(migrations);
        
        worldProfileService = new WorldProfileService(this);
        worldProfileService.load();
        dev.zellys.guard.world.WorldRules worldRules = new dev.zellys.guard.world.WorldRules(this, worldProfileService);
        getServer().getPluginManager().registerEvents(worldRules, this);
        worldProfileService.onReload(worldRules::applyAll);
        worldRules.applyAll();
        getServer().getServicesManager().register(WorldProfileService.class, worldProfileService, this, org.bukkit.plugin.ServicePriority.Normal);

        GuardApiImpl apiImpl = new GuardApiImpl(this);
        getServer().getServicesManager().register(GuardApi.class, apiImpl, this, org.bukkit.plugin.ServicePriority.Normal);

        if (getServer().getPluginManager().getPlugin("ZellysNexus") != null) {
            dev.zellys.guard.link.NexusLink.registerModBridge(this);
        }

        List<BootReport.Module> reportMods = modules.enableAll();
        // Worlds and the database are not registry modules but belong to the same fixed list (ORD-1).
        reportMods.add(new BootReport.Module("worlds", guardConfig.module("worlds") ? BootReport.State.LOADED : BootReport.State.DISABLED, 0L));
        reportMods.add(new BootReport.Module("database", database != null ? BootReport.State.LOADED : BootReport.State.FAILED, 0L));
        BootReport report = new BootReport(getPluginMeta().getVersion(), translator.language(), integrationsModule.integrations(), reportMods);
        dev.zellys.guard.boot.GuardBoot.install(this, report);
        dev.zellys.guard.setup.SetupNotice.refresh(this);
        getServer().getPluginManager().registerEvents(new dev.zellys.guard.setup.SetupNoticeListener(this), this);
        dev.zellys.guard.dialog.DialogBridgeFactory.probeBedrockBridge(this);
        this.autoReloadService = new dev.zellys.guard.config.AutoReloadService(this);
        this.autoReloadService.start();
        dev.zellys.guard.privacy.Retention.start(this);
        dev.zellys.guard.metrics.PluginMetrics.start(this);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            dev.zellys.guard.link.GuardPlaceholders.register(this);
        }
    }

    @Override
    public void onDisable() {
        if (autoReloadService != null) {
            autoReloadService.stop();
        }
        if (getServer() != null) {
            if (getServer().getServicesManager() != null) {
                getServer().getServicesManager().unregisterAll(this);
            }
            if (getServer().getAsyncScheduler() != null) {
                getServer().getAsyncScheduler().cancelTasks(this);
            }
            if (getServer().getGlobalRegionScheduler() != null) {
                getServer().getGlobalRegionScheduler().cancelTasks(this);
            }
        }
        if (modules != null) modules.disableAll();
        org.bukkit.event.HandlerList.unregisterAll(this);
        dev.zellys.guard.dialog.DialogState.clearAll();
        dev.zellys.guard.dialog.DialogActionGuard.clearAll();
        dev.zellys.guard.dialog.impl.ModDialogBridge.clearAll();
        if (database != null) database.stop();
        if (translator != null) getLogger().info(translator.get(TranslationKey.PLUGIN_DISABLED));
    }

    private void applyDelivery() {
        dev.zellys.guard.text.DeliverySettings.apply(org.bukkit.configuration.file.YamlConfiguration
                .loadConfiguration(new java.io.File(getDataFolder(), "config.yml"))
                .getConfigurationSection(dev.zellys.guard.text.Delivery.PATH));
    }

    public long reloadAll() {
        long start = System.currentTimeMillis();
        configFiles.mergeAll();
        guardConfig = GuardConfig.load(configFiles);
        dev.zellys.guard.text.Messages.configure(guardConfig);
        applyDelivery();
        
        Path langDir = getDataFolder().toPath().resolve("lang");
        List<String> enabledBundledCodes = new ArrayList<>();
        org.bukkit.configuration.file.YamlConfiguration langCfg = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(langDir.resolve("lang.yml").toFile());
        org.bukkit.configuration.ConfigurationSection langs = langCfg.getConfigurationSection("languages");
        if (langs != null) {
            for (String key : langs.getKeys(false)) {
                if (langs.getBoolean(key)) enabledBundledCodes.add(key);
            }
        }
        LangFiles.sync(langDir, enabledBundledCodes, guardConfig.replaceTranslations());
        translator = new Translator(langDir, dev.zellys.guard.link.NexusLink.language(this, guardConfig, langDir), guardConfig.fallbackString());
        
        if (worldProfileService != null) {
            worldProfileService.reload();
            dev.zellys.guard.link.NexusLink.clearWorldProfileCache(this);
        }

        if (getServer().getPluginManager().getPlugin("ZellysNexus") != null) {
            dev.zellys.guard.link.NexusLink.registerModBridge(this);
        }

        modules.syncWantedModules(guardConfig.modules());
        if (autoReloadService != null) {
            autoReloadService.start();
        }
        dev.zellys.guard.setup.SetupNotice.refresh(this);
        dev.zellys.guard.dialog.GuardDialogStyles.configure(guardConfig);
        dev.zellys.guard.dialog.impl.ModDialogBridge.refreshOpen(this);
        long took = System.currentTimeMillis() - start;
        if (fileLog != null) fileLog.info(translator.get(TranslationKey.CONSOLE_RELOADED, took));
        if (fileLog != null) fileLog.debug("Reload: language=" + translator.language() + ", modules=" + guardConfig.modules());
        return took;
    }

    public dev.zellys.guard.storage.FileLog fileLog() { return fileLog; }
    public Translator translator() { return translator; }
    public ConfigSchema schema() { return schema; }
    public ConfigFiles configFiles() { return configFiles; }
    public GuardConfig guardConfig() { return guardConfig; }
    public Database database() { return database; }
    public ModuleRegistry modules() { return modules; }
    public GuardCommand guardCommand() { return guardCommand; }
    public LoggingModule loggingModule() { return loggingModule; }
    public WorldProfileService worldProfileService() { return worldProfileService; }
    public void addMigrations(List<Migration> m) { migrations.addAll(m); }
}
