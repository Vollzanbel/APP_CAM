#!/usr/bin/env bash
# Runs one step and leaves its last lines as a note on the page of the run, where anybody can read them.
#   run.sh <title> <command ...>
title=$1
shift
"$@" 2>&1 | tee step.log
code=${PIPESTATUS[0]}
kind=notice
[ "$code" = 0 ] || kind=error
text=$(grep -v '^ *$' step.log | tail -40 | cut -c 1-400 | tail -c 3600 | sed -e 's/%/%25/g' | tr -d '\r' | awk 'BEGIN { ORS = "%0A" } { print }')
echo "::$kind title=$title::$text"
exit "$code"
