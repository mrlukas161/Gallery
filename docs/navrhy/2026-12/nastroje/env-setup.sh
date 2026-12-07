#!/bin/bash
# Galéria+: Android SDK a zrkadlo Maven Central pre lokálnu kompiláciu (Gradle)
SDK=/opt/android-sdk
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  mkdir -p "$SDK/cmdline-tools"
  U=https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
  curl -fsSL -o /tmp/clt.zip "$U" && unzip -q -o /tmp/clt.zip -d "$SDK/cmdline-tools" \
    && mv "$SDK/cmdline-tools/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -f /tmp/clt.zip
fi
SM="$SDK/cmdline-tools/latest/bin/sdkmanager"
if [ -x "$SM" ]; then
  yes | "$SM" --licenses > /dev/null 2>&1 || true
  "$SM" "platform-tools" "platforms;android-36" "build-tools;36.0.0" > /dev/null 2>&1 || true
fi
mkdir -p /root/.gradle/init.d
cat > /root/.gradle/init.d/central-mirror.gradle <<'EOF'
// Zrkadlo Maven Central pred mavenCentral(): repo.maven.apache.org tu často vracia HTTP 429
def mirror = 'https://maven-central.storage-download.googleapis.com/maven2/'
settingsEvaluated { settings ->
    [settings.pluginManagement.repositories, settings.dependencyResolutionManagement.repositories].each { repos ->
        def r = repos.maven { url = mirror; name = 'CentralMirror' }
        repos.remove(r)
        repos.addFirst(r)
    }
}
EOF
if [ -d gallery ]; then echo "sdk.dir=$SDK" > gallery/local.properties; fi
exit 0
