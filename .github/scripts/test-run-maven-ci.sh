#!/usr/bin/env bash
# Exercise recovery without contacting a repository or touching the user's Maven cache.
set -euo pipefail

readonly repository_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
readonly runner="${repository_root}/.github/scripts/run-maven-ci.sh"
readonly fixture_parent="$(cd "${TMPDIR:-/tmp}" && pwd -P)"
readonly fixture_root="$(mktemp -d "${fixture_parent}/coparking-maven-ci-tests.XXXXXX")"
cleanup_fixture() {
  case "${fixture_root}" in
    "${fixture_parent}"/coparking-maven-ci-tests.*)
      if [[ -d ${fixture_root} && ! -L ${fixture_root} ]]; then rm -rf -- "${fixture_root}"; fi ;;
    *) echo 'Refusing to remove an unexpected test fixture path.' >&2 ;;
  esac
}
trap cleanup_fixture EXIT

fail() { echo "FAIL: $*" >&2; exit 1; }

run_case() {
  local scenario="$1" expected_status="$2" expected_calls="$3"
  shift 3
  case_dir="${fixture_root}/${scenario}"
  mkdir -p "${case_dir}/.mvn" "${case_dir}/repository"
  cp "${repository_root}/vehicle-management-backend/vehicle-management/.mvn/ci-settings.xml" "${case_dir}/.mvn/ci-settings.xml"
  touch "${case_dir}/repository/stale.pom.lastUpdated" "${case_dir}/repository/cached.jar"
  cat > "${case_dir}/mvnw" <<'STUB'
#!/usr/bin/env bash
set -euo pipefail
count=0
if [[ -f calls ]]; then read -r count < calls; fi
count=$((count + 1))
echo "${count}" > calls
printf '%s\n' "$@" > "args.${count}"
printf '%s\n' "${MVNW_REPOURL:-}" > "wrapper-repository.${count}"
case "${SCENARIO}" in
  rate_limit|custom_settings)
    if [[ ${count} == 1 ]]; then
      echo 'Could not transfer artifact from/to central (https://repo.maven.apache.org/maven2): status code: 429, reason phrase: Too Many Requests'
      exit 1
    fi ;;
  unavailable)
    if [[ ${count} == 1 ]]; then echo 'status code: 503, Service Unavailable'; exit 1; fi ;;
  persistent_limit)
    echo 'https://repo.maven.apache.org/maven2 status code: 429, Too Many Requests'; exit 1 ;;
  test_failure) echo '[ERROR] Tests run: 1, Failures: 1'; exit 17 ;;
  missing_artifact) echo '[ERROR] Could not find artifact missing:dependency:jar:1.0.0; PluginResolutionException'; exit 1 ;;
  unauthorized) echo '[ERROR] status code: 401, Unauthorized'; exit 1 ;;
esac
STUB
  chmod +x "${case_dir}/mvnw"
  local actual_status=0
  (
    cd "${case_dir}"
    SCENARIO="${scenario}" MAVEN_CI_LOCAL_REPOSITORY="${case_dir}/repository" \
      MAVEN_CI_MAX_ATTEMPTS=3 MAVEN_CI_RETRY_DELAY_SECONDS=0 MAVEN_CI_RETRY_JITTER_SECONDS=0 \
      bash "${runner}" "$@"
  ) > "${case_dir}/output.log" 2>&1 || actual_status=$?
  [[ ${actual_status} == "${expected_status}" ]] || { cat "${case_dir}/output.log"; fail "${scenario}: exit ${actual_status}, expected ${expected_status}"; }
  [[ $(cat "${case_dir}/calls") == "${expected_calls}" ]] || fail "${scenario}: unexpected retry count"
  [[ ! -f ${case_dir}/repository/stale.pom.lastUpdated ]] || fail "${scenario}: failed download marker retained"
  [[ -f ${case_dir}/repository/cached.jar ]] || fail "${scenario}: valid cache removed"
  if grep -Fxq -- '-U' "${case_dir}/args.1"; then fail "${scenario}: unnecessary metadata refresh on first attempt"; fi
  grep -Fxq -- '-Daether.connector.http.retryHandler.count=3' "${case_dir}/args.1" || fail "${scenario}: native transport retries missing"
  echo "PASS: ${scenario}"
}

run_case rate_limit 0 2 clean compile
grep -Fxq -- '--settings' "${case_dir}/args.2" || fail '429 did not select the mirror'
grep -Fq 'maven-central.storage-download.googleapis.com' "${case_dir}/wrapper-repository.2" || fail 'wrapper mirror missing'
grep -Fxq -- '-U' "${case_dir}/args.2" || fail 'failed lookup was not refreshed on retry'
grep -Fxq -- 'clean' "${case_dir}/args.2" || fail 'original goals were lost'

run_case unavailable 0 2 verify
if grep -Fxq -- '--settings' "${case_dir}/args.2"; then fail '503 unexpectedly replaced settings'; fi

run_case custom_settings 0 2 --settings custom-settings.xml verify
[[ $(grep -Fxc -- '--settings' "${case_dir}/args.2") == 1 ]] || fail 'custom settings were overridden'
grep -Fxq -- 'custom-settings.xml' "${case_dir}/args.2" || fail 'custom settings were lost'

run_case test_failure 17 1 test
run_case missing_artifact 1 1 compile
run_case unauthorized 1 1 package
run_case persistent_limit 1 3 package
echo 'All 7 Maven CI recovery checks passed.'
