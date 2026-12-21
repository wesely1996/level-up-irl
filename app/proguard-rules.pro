# Project-specific R8 rules. Compose and AndroidX ship their own consumer rules.

# Anthropic Java SDK (bring-your-own-key Claude provider): it ships its own R8 rules
# (META-INF/proguard/*.pro); the lines below only silence references to annotation-only
# and Java-desktop classes that Android does not have.
# The SDK's structured-output schema generator (unused here) references reflection
# APIs that Android doesn't have.
-dontwarn java.lang.reflect.AnnotatedType
-dontwarn java.lang.reflect.AnnotatedParameterizedType
-dontwarn com.github.victools.jsonschema.**
-dontwarn com.google.auto.value.AutoValue
