#!/bin/sh
# Fails when Swift sources force-unwrap, force-try, force-cast or declare an implicitly-unwrapped optional.
if grep -rnE 'try!|as!|[]A-Za-z0-9_)>]!([^=]|$)' --include='*.swift' iosApp; then
  echo "Swift force operators are not allowed (house rule)." >&2
  exit 1
fi
