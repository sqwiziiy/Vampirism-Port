package de.teamlapen.lib.util;

/**
 * Simple version wrapper. Replaces Forge's DefaultArtifactVersion-based implementation.
 * Parses versions in the form major.minor.patch[-qualifier][+extra]
 */
public class QualifiedVersion implements Comparable<QualifiedVersion> {

    private final String versionString;
    private final TYPE type;
    private final int major, minor, patch;

    public QualifiedVersion(String version) {
        this.versionString = version;
        String qualifier = null;
        int dashIdx = version.indexOf('-');
        String mainPart = dashIdx >= 0 ? version.substring(0, dashIdx) : version;
        if (dashIdx >= 0) qualifier = version.substring(dashIdx + 1);
        String[] parts = mainPart.split("\\.");
        major = parts.length > 0 ? safeInt(parts[0]) : 0;
        minor = parts.length > 1 ? safeInt(parts[1]) : 0;
        patch = parts.length > 2 ? safeInt(parts[2]) : 0;
        TYPE type = TYPE.RELEASE;
        if (qualifier != null) {
            if (qualifier.contains("alpha")) {
                type = TYPE.ALPHA;
            } else if (qualifier.contains("beta")) {
                type = TYPE.BETA;
            } else if (qualifier.contains("test")) {
                type = TYPE.TEST;
            } else if (qualifier.contains("build")) {
                type = TYPE.DEV;
            }
        }
        this.type = type;
    }

    private static int safeInt(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }

    public boolean isTestVersion() { return type == TYPE.TEST; }
    public boolean isAlphaVersion() { return type == TYPE.ALPHA; }
    public boolean isBetaVersion() { return type == TYPE.BETA; }
    public boolean isReleaseVersion() { return type == TYPE.RELEASE; }
    public boolean isDevVersion() { return type == TYPE.DEV; }

    public int getMajorVersion() { return major; }
    public int getMinorVersion() { return minor; }
    public int getPatchVersion() { return patch; }

    @Override
    public int compareTo(QualifiedVersion other) {
        if (this.major != other.major) return Integer.compare(this.major, other.major);
        if (this.minor != other.minor) return Integer.compare(this.minor, other.minor);
        return Integer.compare(this.patch, other.patch);
    }

    @Override
    public String toString() { return versionString; }

    enum TYPE { RELEASE, BETA, ALPHA, TEST, DEV }
}
