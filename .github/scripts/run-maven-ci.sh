#!/usr/bin/env bash

# Retry transient repository errors without retrying compilation or test failures.
# Maven 3.9 uses Resolver's native HTTP transport, rather than Wagon.
set -euo pipefail

readonly max_attempts="${MAVEN_CI_MAX_ATTEMPTS:-4}"
readonly base_delay_seconds="${MAVEN_CI_RETRY_DELAY_SECONDS:-15}"
readonly jitter_seconds="${MAVEN_CI_RETRY_JITTER_SECONDS:-5}"
readonly local_repository="${MAVEN_CI_LOCAL_REPOSITORY:-${HOME}/.m2/repository}"
readonly mirror_settings="${PWD}/.mvn/ci-settings.xml"
readonly mirror_url="https://maven-central.storage-download.googleapis.com/maven2"

if [[ $# -eq 0 ]]; then
  echo "Usage: run-maven-ci.sh <Maven arguments>" >&2
  exit 2
fi
if ! [[ ${max_attempts} =~ ^[1-9][0-9]*$ && ${max_attempts} -le 10 &&
        ${base_delay_seconds} =~ ^[0-9]+$ && ${jitter_seconds} =~ ^[0-9]+$ ]]; then
  echo "Invalid Maven CI retry configuration." >&2
  exit 2
fi

custom_settings=false
for argument in "$@"; do
  case "${argument}" in
    -s|--settings|-s?*|--settings=*) custom_settings=true ;;
  esac
done
use_mirror=false
attempt_log=""
trap 'if [[ -n ${attempt_log} ]]; then rm -f "${attempt_log}"; fi' EXIT

clear_failed_download_markers() {
  if [[ -d "${local_repository}" ]]; then
    local resolved_repository
    resolved_repository="$(cd "${local_repository}" && pwd -P)"
    if [[ ${resolved_repository} == / || ${resolved_repository} == "$(cd "${HOME}" && pwd -P)" ]]; then
      echo "Refusing to clean a Maven repository at a filesystem or home root." >&2
      exit 2
    fi
    find "${resolved_repository}" -type f -name '*.lastUpdated' -delete
  fi
}

is_repository_failure() {
  local log_file="$1"
  grep -Eqi \
    'status code: (429|500|502|503|504)|returned error: (429|500|502|503|504)|Too Many Requests|Connection (reset|timed out)|Connect timed out|Read timed out|Unknown host|Name or service not known|Temporary failure in name resolution' \
    "${log_file}"
}

# Repair cached failed downloads without refreshing all metadata on successful builds.
clear_failed_download_markers

for ((attempt = 1; attempt <= max_attempts; attempt++)); do
  attempt_log="$(mktemp)"
  echo "Maven CI attempt ${attempt}/${max_attempts}"
  maven_args=(
    -B -ntp
    "-Dmaven.repo.local=${local_repository}"
    -Daether.connector.basic.threads=4
    -Daether.connector.http.maxConnectionsPerRoute=4
    -Daether.connector.http.retryHandler.count=3
    -Daether.connector.http.retryHandler.interval=10000
    -Daether.connector.http.retryHandler.intervalMax=60000
  )
  if [[ ${attempt} -gt 1 ]]; then maven_args+=(-U); fi
  if [[ ${use_mirror} == true ]]; then
    maven_args+=(--settings "${mirror_settings}")
    # Cover the Maven distribution download too, if wrapper bootstrapping failed.
    export MVNW_REPOURL="${mirror_url}"
  fi

  set +e
  ./mvnw "${maven_args[@]}" "$@" 2>&1 | tee "${attempt_log}"
  maven_status=${PIPESTATUS[0]}
  set -e

  if [[ ${maven_status} -eq 0 ]]; then
    exit 0
  fi

  if ! is_repository_failure "${attempt_log}" || [[ ${attempt} -eq ${max_attempts} ]]; then
    exit "${maven_status}"
  fi

  if [[ ${use_mirror} == false && ${custom_settings} == false ]] &&
     grep -Eqi '429|Too Many Requests' "${attempt_log}" &&
     grep -Eq 'repo\.maven\.apache\.org/maven2|repo1\.maven\.org/maven2' "${attempt_log}"; then
    if [[ ! -f ${mirror_settings} ]]; then
      echo "Missing Maven Central mirror settings: ${mirror_settings}" >&2
      exit 2
    fi
    use_mirror=true
    echo "Maven Central rate limit detected; retrying with Google's Maven Central mirror." >&2
  fi

  rm -f "${attempt_log}"
  clear_failed_download_markers
  delay_seconds=$((base_delay_seconds * (2 ** (attempt - 1))))
  if [[ ${delay_seconds} -gt 120 ]]; then delay_seconds=120; fi
  delay_seconds=$((delay_seconds + RANDOM % (jitter_seconds + 1)))
  echo "Transient Maven repository failure detected; retrying in ${delay_seconds}s..." >&2
  sleep "${delay_seconds}"
done

