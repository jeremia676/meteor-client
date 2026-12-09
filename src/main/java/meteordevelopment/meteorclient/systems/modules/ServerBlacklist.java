/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.systems.modules;

import com.google.gson.Gson;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.game.GameJoinedEvent;
import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.System;
import meteordevelopment.meteorclient.systems.Systems;
import meteordevelopment.meteorclient.systems.config.Config;
import meteordevelopment.meteorclient.utils.network.Http;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.ClientConnection;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * Downloads the public list of servers on which cheats are always disabled.
 *
 * <p>The list lives in the {@code jeremia676/server-blacklist} repository and can be edited by anyone through a
 * pull request. It is fetched at startup and refreshed hourly, the last successful body is cached so the client
 * also works offline.
 */
public class ServerBlacklist extends System<ServerBlacklist> {
    public static final String DEFAULT_URL = "https://raw.githubusercontent.com/jeremia676/server-blacklist/main/blacklist.json";

    private static final long REFRESH_INTERVAL = 60L * 60L * 1000L;
    private static final String CACHE_FILE = "server-blacklist.json";
    private static final String ETAG_FILE = "server-blacklist.etag";

    private static final Gson GSON = new Gson();

    private volatile Set<String> servers = Set.of();
    private volatile String updated;
    private volatile long lastUpdate;
    private volatile boolean updating;

    private volatile boolean blacklisted;
    private volatile String address = "";
    private int recheckTicks;

    public ServerBlacklist() {
        // Nothing to save, the list is downloaded and cached as plain json.
        super(null);
    }

    public static ServerBlacklist get() {
        return Systems.get(ServerBlacklist.class);
    }

    /**
     * Whether the server currently joined is on the list. Cheap enough to call from render code.
     */
    public static boolean isBlacklisted() {
        ServerBlacklist blacklist = get();
        return blacklist != null && blacklist.onList();
    }

    /**
     * Forces a download, e.g. after the url was changed in the config.
     */
    public static void refresh() {
        ServerBlacklist blacklist = get();
        if (blacklist != null) blacklist.update(true);
    }

    @Override
    public void init() {
        readCache();
        update(true);
    }

    public boolean onList() {
        return blacklisted;
    }

    public String getAddress() {
        return address;
    }

    public int size() {
        return servers.size();
    }

    public String getUpdated() {
        return updated;
    }

    // Sessions

    @EventHandler
    private void onGameJoined(GameJoinedEvent event) {
        blacklisted = false;
        address = "";
        evaluate();

        // The connection can still be swapped in right after the join event, so check again shortly.
        recheckTicks = 60;
        update(false);
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        blacklisted = false;
        address = "";
        recheckTicks = 0;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (recheckTicks > 0 && --recheckTicks == 0) evaluate();

        // Only looks at the clock unless an hour passed
        update(false);
    }

    /**
     * Re-checks the current server and returns whether it is on the list. Call this instead of {@link #isBlacklisted()}
     * right after joining, the event order is not guaranteed.
     */
    public boolean evaluate() {
        boolean wasBlacklisted = blacklisted;

        address = currentAddress();
        blacklisted = matches(address);

        if (blacklisted && !wasBlacklisted) {
            MeteorClient.LOG.info("{} is on the cheat blacklist, cheats are disabled.", address);

            // A late detection has to switch the cheats off as well.
            CheatGate gate = CheatGate.get();
            if (gate != null) gate.onBlacklistChanged();
        }

        return blacklisted;
    }

    /**
     * The server entry holds the address as the player typed it, which is what the list stores. The connection
     * address is only a fallback (and resolves to an IP), used when the join event fired before the entry existed.
     */
    private static String currentAddress() {
        if (mc == null) return "";

        if (mc.getCurrentServerEntry() != null) {
            String value = normalize(mc.getCurrentServerEntry().address);
            if (!value.isEmpty()) return value;
        }

        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (handler == null) return "";

        ClientConnection connection = handler.getConnection();
        SocketAddress socketAddress = connection == null ? null : connection.getAddress();
        if (!(socketAddress instanceof InetSocketAddress inet)) return "";

        String host = inet.getHostString();
        if (host == null || host.isBlank()) return "";

        return normalize(host);
    }

    /**
     * An entry covers its own host and every subdomain of it, so one line per server network is enough.
     */
    private boolean matches(String host) {
        if (host.isEmpty()) return false;

        for (String entry : servers) {
            if (host.equals(entry) || host.endsWith("." + entry)) return true;
        }

        return false;
    }

    /**
     * Brings an address into the shape used by the list: lowercase, no scheme, no path, no port.
     */
    public static String normalize(String address) {
        if (address == null) return "";

        String value = address.trim().toLowerCase(Locale.ROOT);

        int scheme = value.indexOf("://");
        if (scheme >= 0) value = value.substring(scheme + 3);

        int slash = value.indexOf('/');
        if (slash >= 0) value = value.substring(0, slash);

        if (value.endsWith(".")) value = value.substring(0, value.length() - 1);

        // The list is keyed by domain, the port never matters.
        int close = value.lastIndexOf(']');
        int colon = value.lastIndexOf(':');
        if (colon > close) {
            boolean port = colon < value.length() - 1;
            for (int i = colon + 1; port && i < value.length(); i++) port = Character.isDigit(value.charAt(i));

            if (port) value = value.substring(0, colon);
        }

        if (value.startsWith("[") && value.endsWith("]")) value = value.substring(1, value.length() - 1);

        return value;
    }

    // Download

    private void update(boolean force) {
        if (!enabled()) return;

        long now = java.lang.System.currentTimeMillis();
        if (!force && now - lastUpdate < REFRESH_INTERVAL) return;

        synchronized (this) {
            if (updating) return;

            updating = true;
            lastUpdate = now;
        }

        Thread thread = new Thread(this::download, "Meteor-Blacklist");
        thread.setDaemon(true);
        thread.start();
    }

    private void download() {
        try {
            String etag = readEtag();

            Http.Request request = Http.get(url()).ignoreExceptions();
            if (etag != null && !etag.isEmpty()) request.header("If-None-Match", etag);

            HttpResponse<String> response = request.sendStringResponse();
            int code = response.statusCode();

            // Not modified, the cache is still current
            if (code == 304) return;

            if (code == Http.SUCCESS) {
                String body = response.body();
                if (apply(body)) {
                    writeCache(body, response.headers().firstValue("ETag").orElse(""));
                }
            } else {
                MeteorClient.LOG.warn("Could not load the server blacklist (HTTP {}).", code);
            }
        } catch (Exception e) {
            MeteorClient.LOG.warn("Could not load the server blacklist.", e);
        } finally {
            updating = false;

            // Evaluate on the main thread, toggling modules from the download thread is not safe.
            recheckTicks = 1;
        }
    }

    private boolean apply(String body) {
        try {
            Response response = GSON.fromJson(body, Response.class);
            if (response == null || response.servers == null) return false;

            Set<String> parsed = new HashSet<>();
            for (Entry entry : response.servers) {
                if (entry == null || entry.address == null) continue;

                String value = normalize(entry.address);
                if (!value.isEmpty()) parsed.add(value);
            }

            servers = Set.copyOf(parsed);
            updated = response.updated;

            return true;
        } catch (Exception e) {
            MeteorClient.LOG.warn("The server blacklist could not be parsed.", e);
            return false;
        }
    }

    // Cache

    private void readCache() {
        File file = new File(MeteorClient.FOLDER, CACHE_FILE);
        if (!file.exists()) return;

        try {
            apply(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            MeteorClient.LOG.warn("Could not read the cached server blacklist.", e);
        }
    }

    private void writeCache(String body, String etag) {
        try {
            Files.writeString(new File(MeteorClient.FOLDER, CACHE_FILE).toPath(), body, StandardCharsets.UTF_8);
            Files.writeString(new File(MeteorClient.FOLDER, ETAG_FILE).toPath(), etag == null ? "" : etag, StandardCharsets.UTF_8);
        } catch (Exception e) {
            MeteorClient.LOG.warn("Could not cache the server blacklist.", e);
        }
    }

    private String readEtag() {
        File file = new File(MeteorClient.FOLDER, ETAG_FILE);
        if (!file.exists()) return null;

        try {
            return Files.readString(file.toPath(), StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            return null;
        }
    }

    // Config

    private boolean enabled() {
        Config config = Config.get();
        return config == null || config.serverBlacklist.get();
    }

    private String url() {
        Config config = Config.get();
        if (config == null) return DEFAULT_URL;

        String value = config.serverBlacklistUrl.get();
        return value == null || value.isBlank() ? DEFAULT_URL : value.trim();
    }

    private static class Response {
        int version;
        String updated;
        List<Entry> servers;
    }

    private static class Entry {
        String address;
        String note;
    }
}
