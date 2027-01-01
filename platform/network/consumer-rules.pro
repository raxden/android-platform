# Suspend functions of a Retrofit service that return NetworkResponse<Body, ErrorBody>: Retrofit reads those two types
# from the generic signature. In full mode, R8 removes the type arguments of a class that is not kept, and then every
# call fails, only in minified builds. NetworkResponseAdapter 5.0.0 ships no rule for it.
-keep,allowobfuscation,allowshrinking class com.haroldadmin.cnradapter.NetworkResponse
