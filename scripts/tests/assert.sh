# Assertions for scripts/tests/*.test.sh. Each prints "PASS <name>" or "FAIL <name>: <why>"; scripts/tests/run.sh
# counts those lines. Source it.

assert_eq() {
  local expected=$1 actual=$2 name=$3
  if [ "$expected" = "$actual" ]; then
    echo "PASS $name"
  else
    echo "FAIL $name: expected '$expected', got '$actual'"
  fi
}

assert_contains() {
  local haystack=$1 needle=$2 name=$3
  if [[ "$haystack" == *"$needle"* ]]; then
    echo "PASS $name"
  else
    echo "FAIL $name: '$needle' not in '$haystack'"
  fi
}
