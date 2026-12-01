#!/usr/bin/env bash
set -euo pipefail

# Persist Android/Java environment variables in ~/.bashrc for non-interactive shells
sed -i '/case \$- in/,/esac/d' "$HOME/.bashrc" 2>/dev/null || true
grep -qxF 'export ANDROID_HOME=/opt/android-sdk' "$HOME/.bashrc" || echo 'export ANDROID_HOME=/opt/android-sdk' >> "$HOME/.bashrc"
grep -qxF 'export ANDROID_SDK_ROOT=/opt/android-sdk' "$HOME/.bashrc" || echo 'export ANDROID_SDK_ROOT=/opt/android-sdk' >> "$HOME/.bashrc"
grep -qxF 'export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64' "$HOME/.bashrc" || echo 'export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64' >> "$HOME/.bashrc"
grep -qxF 'export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"' "$HOME/.bashrc" || echo 'export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"' >> "$HOME/.bashrc"

export ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

# Configure Gradle init script to use Google's Maven Central GCS mirror (avoids 429 rate limits in cloud environments)
mkdir -p "$HOME/.gradle/init.d"
cat << 'EOF' > "$HOME/.gradle/init.d/maven-mirror.gradle"
def mirrorUrl = "https://maven-central.storage-download.googleapis.com/maven2"
allprojects {
    buildscript {
        repositories.all { repo ->
            if (repo instanceof MavenArtifactRepository && repo.url.toString().contains("repo.maven.apache.org/maven2")) {
                repo.url = uri(mirrorUrl)
            }
        }
    }
    repositories.all { repo ->
        if (repo instanceof MavenArtifactRepository && repo.url.toString().contains("repo.maven.apache.org/maven2")) {
            repo.url = uri(mirrorUrl)
        }
    }
}
settingsEvaluated { settings ->
    settings.pluginManagement.repositories.all { repo ->
        if (repo instanceof MavenArtifactRepository && repo.url.toString().contains("repo.maven.apache.org/maven2")) {
            repo.url = uri(mirrorUrl)
        }
    }
    settings.dependencyResolutionManagement.repositories.all { repo ->
        if (repo instanceof MavenArtifactRepository && repo.url.toString().contains("repo.maven.apache.org/maven2")) {
            repo.url = uri(mirrorUrl)
        }
    }
}
EOF

# Ensure local.properties points to the installed Android SDK without overwriting an existing MAPS_API_KEY
if [ ! -f local.properties ]; then
    printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
elif ! grep -q '^sdk\.dir=' local.properties; then
    printf 'sdk.dir=%s\n' "$ANDROID_HOME" >> local.properties
fi

# Ensure Gradle wrapper is executable and pre-warm dependencies + verify unit tests
chmod +x ./gradlew
./gradlew testDebugUnitTest --no-daemon
