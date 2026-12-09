# Source this to put the sdkman JDK named in .sdkmanrc first on PATH:  . ./env.sh
# (`sdk env` does the same in an interactive shell with sdkman loaded.)
_jfocal_java="$(sed -n 's/^java=//p' "$(dirname "${BASH_SOURCE[0]:-$0}")/.sdkmanrc")"
export JAVA_HOME="${SDKMAN_DIR:-$HOME/.sdkman}/candidates/java/${_jfocal_java}"
export PATH="$JAVA_HOME/bin:$PATH"
unset _jfocal_java
