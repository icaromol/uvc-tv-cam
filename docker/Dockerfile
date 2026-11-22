FROM eclipse-temurin:17-jdk-jammy@sha256:96ac8197b2cbc2bb0f9fbcbf91dbb0015f43b3c76a1cb351892da12e7bb91bed

ARG CMDLINE_TOOLS=14742923
ARG PLATFORM=android-34
ARG BUILD_TOOLS=34.0.0
# Trust on first use: developer.android.com lists no SHA-256 for this tools version (checked 2026-11-22).
ARG CMDLINE_TOOLS_SHA256=04453066b540409d975c676d781da1477479dde3761310f1a7eb92a1dfb15af7

ENV ANDROID_HOME=/opt/android-sdk \
    ANDROID_SDK_ROOT=/opt/android-sdk \
    ANDROID_USER_HOME=/gradle-cache/android \
    GRADLE_USER_HOME=/gradle-cache \
    PATH=/opt/android-sdk/cmdline-tools/latest/bin:$PATH

RUN apt-get update && apt-get install -y --no-install-recommends unzip curl ca-certificates \
    && rm -rf /var/lib/apt/lists/*

RUN mkdir -p ${ANDROID_HOME}/cmdline-tools \
    && curl -fsSL -o /tmp/tools.zip https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS}_latest.zip \
    && echo "${CMDLINE_TOOLS_SHA256}  /tmp/tools.zip" | sha256sum -c - \
    && unzip -q /tmp/tools.zip -d ${ANDROID_HOME}/cmdline-tools \
    && mv ${ANDROID_HOME}/cmdline-tools/cmdline-tools ${ANDROID_HOME}/cmdline-tools/latest \
    && rm /tmp/tools.zip \
    # Building this image accepts the Android SDK License Agreement: https://developer.android.com/studio/terms
    && yes | sdkmanager --licenses >/dev/null \
    && sdkmanager "platforms;${PLATFORM}" "build-tools;${BUILD_TOOLS}" \
    && chmod -R a+rwX ${ANDROID_HOME}

RUN mkdir -p /gradle-cache/android && chmod -R 777 /gradle-cache
WORKDIR /workspace
