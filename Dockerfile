# Build and test tooling for this fork. The app source is mounted at run time (compose.yaml).

# Ubuntu-based rather than Alpine: Google's aapt2 and Robolectric's native graphics need glibc.
FROM eclipse-temurin:21.0.13.1_2-jdk-noble@sha256:94b1944cddd1829ecf6adec6f7b0dd9eb8727320d91309cf053ee9429baf5630 AS sdk

ARG CMDLINE_TOOLS_BUILD=17093898
ARG CMDLINE_TOOLS_SHA1=004febf4fc1c08a429c3a8bb9811ce5b48c69652

RUN apt-get update \
  && apt-get install -y --no-install-recommends unzip curl ca-certificates \
  && rm -rf /var/lib/apt/lists/*

RUN curl -fsSL -o /tmp/tools.zip \
    "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_BUILD}_latest.zip" \
  && echo "${CMDLINE_TOOLS_SHA1}  /tmp/tools.zip" | sha1sum -c - \
  && unzip -q /tmp/tools.zip -d /opt/tools \
  && rm /tmp/tools.zip

# Answering "y" accepts the Android SDK licence: https://developer.android.com/studio/terms
RUN yes | /opt/tools/cmdline-tools/bin/sdkmanager --sdk_root=/opt/android-sdk --licenses > /dev/null \
  && /opt/tools/cmdline-tools/bin/sdkmanager --sdk_root=/opt/android-sdk \
    "platforms;android-36" "build-tools;35.0.0" "platform-tools"

FROM eclipse-temurin:21.0.13.1_2-jdk-noble@sha256:94b1944cddd1829ecf6adec6f7b0dd9eb8727320d91309cf053ee9429baf5630

ENV ANDROID_HOME=/opt/android-sdk
COPY --from=sdk /opt/android-sdk /opt/android-sdk
WORKDIR /app
