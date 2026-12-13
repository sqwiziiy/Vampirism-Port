package de.teamlapen.lib.lib.util;

import com.google.common.io.ByteStreams;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import de.teamlapen.lib.VampLib;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import de.teamlapen.lib.util.QualifiedVersion;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Version Checker.
 * @deprecated Not used in primary gameplay path.
 */
@Deprecated
public class VersionChecker implements Runnable {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final int MAX_HTTP_REDIRECTS = Integer.getInteger("http.maxRedirects", 20);
    private static final String MC_VERSION = "1.20.1";

    public static VersionInfo executeVersionCheck(String updateUrl, @NotNull QualifiedVersion currentVersion, boolean stats) {
        VersionChecker checker = new VersionChecker(updateUrl, currentVersion, stats);
        Thread t = new Thread(checker);
        t.setDaemon(true);
        t.start();
        return checker.versionInfo;
    }

    private final boolean stats;
    private final String UPDATE_FILE_URL;
    private final @NotNull VersionInfo versionInfo;
    private final QualifiedVersion currentVersion;

    protected VersionChecker(String update_file_url, @NotNull QualifiedVersion currentVersion, boolean stats) {
        UPDATE_FILE_URL = update_file_url;
        this.currentVersion = currentVersion;
        versionInfo = new VersionInfo(currentVersion);
        this.stats = stats;
    }

    @Override
    public void run() {
        LOGGER.info("Starting version check at {}", UPDATE_FILE_URL);
        String fullUrl = stats ? UPDATE_FILE_URL + getStatsString() : UPDATE_FILE_URL;
        try {
            URL url = new URL(fullUrl);
            check(url);
        } catch (MalformedURLException e) {
            LOGGER.error("Failed to parse update file url ({})", fullUrl);
        } catch (IOException e) {
            LOGGER.error("Failed to perform version check", e);
        } catch (JsonSyntaxException e) {
            LOGGER.error("Failed to parse update file. It seems not well formatted", e);
        }
        versionInfo.checked = true;
    }

    private void check(URL url) throws IOException, JsonSyntaxException {
        InputStream con = openUrlStream(url);
        String data = new String(ByteStreams.toByteArray(con), StandardCharsets.UTF_8);
        con.close();

        @SuppressWarnings("unchecked")
        Map<String, Object> json = new Gson().fromJson(data, Map.class);
        @SuppressWarnings("unchecked")
        Map<String, String> promos = (Map<String, String>) json.get("promos");
        versionInfo.homePage = (String) json.getOrDefault("homepage", "");
        String rec = promos.get(MC_VERSION + "-recommended");
        String lat = promos.get(MC_VERSION + "-latest");

        Version current = Version.from(currentVersion);
        versionInfo.currentVersion = current;
        Version possibleTarget = null;
        if (current.type == Version.TYPE.RELEASE) {
            if (rec != null) possibleTarget = Version.parse(rec);
        } else {
            if (lat != null) possibleTarget = Version.parse(lat);
        }
        if (possibleTarget == null) return;

        if (possibleTarget.compareTo(current) <= 0) return;

        List<String> changes = new ArrayList<>();
        @SuppressWarnings("unchecked")
        Map<String, String> tmp = (Map<String, String>) json.get(MC_VERSION);
        if (tmp != null) {
            List<Version> ordered = new ArrayList<>();
            for (String key : tmp.keySet()) {
                Version ver = Version.parse(key);
                if (ver.compareTo(current) > 0 && ver.compareTo(possibleTarget) <= 0) {
                    ordered.add(ver);
                }
            }
            Collections.sort(ordered);
            for (Version ver : ordered) {
                if (ver.type == Version.TYPE.RELEASE || current.type != Version.TYPE.RELEASE) {
                    changes.add(ver.name + ":\n" + tmp.get(ver.name));
                }
            }
        }
        possibleTarget.setChanges(changes);

        if (VampLib.inDev) {
            LOGGER.debug("Found new version {}, but in dev", possibleTarget);
        } else {
            LOGGER.info("Found new version {}", possibleTarget);
            versionInfo.newVersion = possibleTarget;
        }
    }

    private @NotNull String getStatsString() {
        long modCount = FabricLoader.getInstance().getAllMods().size();
        return "?" +
                "current=" + URLEncoder.encode(currentVersion.getMajorVersion() + "." + currentVersion.getMinorVersion() + "." + currentVersion.getPatchVersion(), StandardCharsets.UTF_8) +
                '&' + "mc=" + URLEncoder.encode(MC_VERSION, StandardCharsets.UTF_8) +
                '&' + "count=" + URLEncoder.encode(String.valueOf(modCount), StandardCharsets.UTF_8) +
                '&' + "side=client";
    }

    private InputStream openUrlStream(URL url) throws IOException {
        URL currentUrl = url;
        for (int redirects = 0; redirects < MAX_HTTP_REDIRECTS; redirects++) {
            URLConnection c = currentUrl.openConnection();
            if (c instanceof HttpURLConnection huc) {
                huc.setInstanceFollowRedirects(false);
                int responseCode = huc.getResponseCode();
                if (responseCode >= 300 && responseCode <= 399) {
                    try {
                        String loc = huc.getHeaderField("Location");
                        currentUrl = new URL(currentUrl, loc);
                        continue;
                    } finally {
                        huc.disconnect();
                    }
                }
            }
            return c.getInputStream();
        }
        throw new IOException("Too many redirects while trying to fetch " + url);
    }

    public static class VersionInfo {
        @Nullable Version newVersion;
        Version currentVersion;
        boolean checked = false;
        String homePage = "";

        VersionInfo(@NotNull QualifiedVersion current) {
            currentVersion = Version.from(current);
        }

        public @NotNull Version getCurrentVersion() { return currentVersion; }
        public @NotNull String getHomePage() { return homePage; }
        public @Nullable Version getNewVersion() { return newVersion; }
        public boolean isChecked() { return checked; }
        public boolean isNewVersionAvailable() { return newVersion != null; }
    }

    public static class Version implements Comparable<Version> {

        static @NotNull Version from(@NotNull QualifiedVersion version) {
            String extra = null;
            String vStr = version.toString();
            int dashIdx = vStr.indexOf('-');
            String qualifier = dashIdx >= 0 ? vStr.substring(dashIdx + 1) : null;
            TYPE type = TYPE.RELEASE;
            if (qualifier != null) {
                if (qualifier.contains("alpha")) {
                    type = TYPE.ALPHA;
                    int i = qualifier.indexOf('+');
                    if (i != -1) extra = qualifier.substring(i + 1);
                } else if (qualifier.contains("beta")) {
                    type = TYPE.BETA;
                    int i = qualifier.indexOf('.', qualifier.indexOf("beta"));
                    if (i != -1) extra = qualifier.substring(i + 1);
                } else if (qualifier.contains("test")) {
                    type = TYPE.TEST;
                }
            }
            return new Version(version.toString(), version.getMajorVersion(), version.getMinorVersion(), version.getPatchVersion(), type, extra);
        }

        static @Nullable Version parse(String s) {
            try {
                return from(new QualifiedVersion(s));
            } catch (Exception e) {
                return null;
            }
        }

        public final String name;
        public final int major, minor, patch;
        public final TYPE type;
        @Nullable public final String extra;
        @Nullable private List<String> changes;
        @Nullable private String url;

        Version(String name, int major, int minor, int patch, TYPE type, @Nullable String extra) {
            this.name = name; this.major = major; this.minor = minor; this.patch = patch;
            this.type = type; this.extra = extra;
        }

        void setChanges(List<String> changes) { this.changes = changes; }
        void setUrl(String url) { this.url = url; }
        public @Nullable List<String> getChanges() { return changes; }
        public @Nullable String getUrl() { return url; }

        @Override
        public int compareTo(@NotNull Version o) {
            if (major != o.major) return Integer.compare(major, o.major);
            if (minor != o.minor) return Integer.compare(minor, o.minor);
            if (patch != o.patch) return Integer.compare(patch, o.patch);
            return type.compareTo(o.type);
        }

        @Override
        public String toString() { return name; }

        public enum TYPE { ALPHA, BETA, TEST, RELEASE }
    }
}
