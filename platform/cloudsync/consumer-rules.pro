# The calls of CloudSaveService are suspend functions that return NetworkResponse<Body, ErrorBody>. Retrofit reads those
# two types from the generic signature. In full mode, R8 removes the type arguments of a class that is not kept, and then
# every call fails, only in minified builds. Retrofit has this same rule for its own Response, but NetworkResponseAdapter
# 5.0.0 ships none. The DTOs need no rule: the ones of Gson keep the fields with @SerializedName.
-keep,allowobfuscation,allowshrinking class com.haroldadmin.cnradapter.NetworkResponse
