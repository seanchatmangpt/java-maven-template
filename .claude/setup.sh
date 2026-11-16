#!/bin/sh
# .claude/setup.sh — Auto-install GraalVM CE 25.0.2 + mvnd 2.0.0-rc-3
# Called by SessionStart hook so every Claude Code session has the right tools.
# Supports macOS (Darwin) and Linux.
#
# NOTE: Uses POSIX sh and full paths for robustness in limited PATH environments.

# ── Set minimal PATH for core utilities ─────────────────────────────────────────
PATH="/usr/bin:/bin:/usr/local/bin:/opt/homebrew/bin:${PATH:-}"
export PATH

# Only exit on error when not being sourced
if [ "${0##*/}" = "setup.sh" ]; then
  set -e
fi

# ── OS Detection ────────────────────────────────────────────────────────────────
OS="$(uname -s 2>/dev/null || echo 'Unknown')"
ARCH="$(uname -m 2>/dev/null || echo 'unknown')"
MVND_VERSION="2.0.0-rc-3"

# ── Map arch to vendor naming ───────────────────────────────────────────────────
# uname -m returns: aarch64 (ARM Mac), x86_64 (Intel Mac/Linux), arm64 (some systems)
# mvnd uses: aarch64, amd64
# GraalVM uses: aarch64, x64
MVND_ARCH="$ARCH"
GRAALVM_ARCH="$ARCH"
case "$ARCH" in
  arm64) MVND_ARCH="aarch64"; GRAALVM_ARCH="aarch64" ;;
  aarch64) MVND_ARCH="aarch64"; GRAALVM_ARCH="aarch64" ;;
  x86_64|amd64) MVND_ARCH="amd64"; GRAALVM_ARCH="x64" ;;
esac

# ── Detect Java Home ─────────────────────────────────────────────────────────────
detect_java_home() {
  # Check for GraalVM first
  for path in \
    "${GRAALVM_HOME:-}" \
    "${HOME}/.graalvm/graalvm-community-openjdk-25.0.2+10.1" \
    "/opt/homebrew/opt/graalvm/tap/graalvm-jdk-25" \
    "/usr/lib/jvm/graalvm-community-openjdk-25.0.2+10.1"
  do
    if [ -n "$path" ] && [ -x "${path}/bin/java" ]; then
      echo "$path"
      return 0
    fi
  done

  # Check for Homebrew OpenJDK on macOS
  for version in 25 24 23 21 17; do
    path="/opt/homebrew/opt/openjdk@${version}"
    if [ -x "${path}/bin/java" ]; then
      echo "$path"
      return 0
    fi
  done

  # Check JAVA_HOME
  if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME}/bin/java" ]; then
    echo "${JAVA_HOME}"
    return 0
  fi

  return 1
}

case "$OS" in
  Darwin)
    # macOS - prefer Homebrew OpenJDK, fallback to user home for GraalVM
    GRAALVM_HOME="${HOME}/.graalvm/graalvm-community-openjdk-25.0.2+10.1"
    MVND_HOME="${HOME}/.mvnd/mvnd-${MVND_VERSION}"
    MVND_URL="https://github.com/apache/maven-mvnd/releases/download/${MVND_VERSION}/maven-mvnd-${MVND_VERSION}-darwin-${MVND_ARCH}.tar.gz"
    GRAALVM_URL="https://github.com/graalvm/graalvm-ce-builds/releases/download/jdk-25.0.2/graalvm-community-jdk-25.0.2_macos-${GRAALVM_ARCH}_bin.tar.gz"
    ;;
  Linux)
    GRAALVM_HOME="${HOME}/.graalvm/graalvm-community-openjdk-25.0.2+10.1"
    MVND_HOME="${HOME}/.mvnd/mvnd-${MVND_VERSION}"
    MVND_URL="https://github.com/apache/maven-mvnd/releases/download/${MVND_VERSION}/maven-mvnd-${MVND_VERSION}-linux-${MVND_ARCH}.tar.gz"
    GRAALVM_URL="https://github.com/graalvm/graalvm-ce-builds/releases/download/jdk-25.0.2/graalvm-community-jdk-25.0.2_linux-${GRAALVM_ARCH}_bin.tar.gz"
    ;;
  *)
    echo "⚠ Unsupported OS: $OS - skipping tool installation" >&2
    exit 0
    ;;
esac

MVND_BIN="${MVND_HOME}/bin/mvnd"

# ── Detect or install Java ───────────────────────────────────────────────────────
DETECTED_JAVA_HOME=$(detect_java_home) || true
if [ -z "$DETECTED_JAVA_HOME" ]; then
  # No Java found, try to install GraalVM
  echo "⬇  No Java found - installing GraalVM CE 25.0.2 for ${OS}/${ARCH}..."
  TMP="${TMPDIR:-/tmp}/graalvm-install-$$"
  mkdir -p "${TMP}"
  if curl -fsSL "${GRAALVM_URL}" -o "${TMP}/graalvm.tar.gz" 2>/dev/null; then
    tar -xzf "${TMP}/graalvm.tar.gz" -C "${TMP}"
    EXTRACTED=$(ls -d "${TMP}"/graalvm-community-* 2>/dev/null | head -1)
    if [ -n "$EXTRACTED" ]; then
      mkdir -p "$(dirname "${GRAALVM_HOME}")"
      mv "${EXTRACTED}" "${GRAALVM_HOME}"
      DETECTED_JAVA_HOME="${GRAALVM_HOME}"
      echo "✓  GraalVM CE 25.0.2 installed at ${GRAALVM_HOME}"
    else
      echo "⚠ Could not find extracted GraalVM directory" >&2
    fi
  else
    echo "⚠ Failed to download GraalVM" >&2
  fi
  rm -rf "${TMP}"
else
  # GraalVM already installed?
  if [ -x "${GRAALVM_HOME}/bin/java" ]; then
    echo "✓  GraalVM CE 25.0.2 already at ${GRAALVM_HOME}"
    DETECTED_JAVA_HOME="${GRAALVM_HOME}"
  else
    echo "✓  Using Java at ${DETECTED_JAVA_HOME}"
  fi
fi

# ── mvnd 2.0.0-rc-3 ─────────────────────────────────────────────────────────────
if [ ! -x "${MVND_BIN}" ]; then
  echo "⬇  Installing mvnd ${MVND_VERSION} for ${OS}/${ARCH}..."
  TMP="${TMPDIR:-/tmp}/mvnd-install-$$"
  mkdir -p "${TMP}"
  if curl -fsSL "${MVND_URL}" -o "${TMP}/mvnd.tar.gz" 2>/dev/null; then
    tar -xzf "${TMP}/mvnd.tar.gz" -C "${TMP}"
    EXTRACTED=$(ls -d "${TMP}"/maven-mvnd-* 2>/dev/null | head -1)
    if [ -n "$EXTRACTED" ]; then
      mkdir -p "$(dirname "${MVND_HOME}")"
      mv "${EXTRACTED}" "${MVND_HOME}"
      echo "✓  mvnd ${MVND_VERSION} installed at ${MVND_HOME}"
    else
      echo "⚠ Could not find extracted mvnd directory" >&2
    fi
  else
    echo "⚠ Failed to download mvnd - using ./mvnw fallback" >&2
  fi
  rm -rf "${TMP}"
else
  echo "✓  mvnd ${MVND_VERSION} already at ${MVND_BIN}"
fi

# ── Export JAVA_HOME for mvnd ───────────────────────────────────────────────────
if [ -n "$DETECTED_JAVA_HOME" ]; then
  export JAVA_HOME="${DETECTED_JAVA_HOME}"
  export PATH="${JAVA_HOME}/bin:${PATH}"
fi

# ── Add mvnd to PATH ─────────────────────────────────────────────────────────────
if [ -x "${MVND_BIN}" ]; then
  export PATH="${MVND_HOME}/bin:${PATH}"
  # Create user-local symlink if possible (no sudo needed)
  LOCAL_BIN="${HOME}/.local/bin"
  if [ -d "${LOCAL_BIN}" ] || mkdir -p "${LOCAL_BIN}" 2>/dev/null; then
    if [ ! -L "${LOCAL_BIN}/mvnd" ] || [ "$(readlink "${LOCAL_BIN}/mvnd" 2>/dev/null)" != "${MVND_BIN}" ]; then
      ln -sf "${MVND_BIN}" "${LOCAL_BIN}/mvnd" 2>/dev/null || true
    fi
  fi
  # Also try /usr/local/bin if writable
  if [ -w /usr/local/bin ] 2>/dev/null; then
    if [ ! -L /usr/local/bin/mvnd ] || [ "$(readlink /usr/local/bin/mvnd 2>/dev/null)" != "${MVND_BIN}" ]; then
      ln -sf "${MVND_BIN}" /usr/local/bin/mvnd 2>/dev/null || true
    fi
  fi
fi
