#!/bin/bash
# Replaces the author's absolute path in the concepts files with the path of this clone.
cd "$(dirname "$0")"
find examples -name "*.yaml" -exec sed -i.bak "s#/Users/ronitsajnani/Desktop/thesis#$(pwd)#g" {} \;
find examples -name "*.yaml.bak" -delete
echo "Paths in concepts files set to $(pwd)"
