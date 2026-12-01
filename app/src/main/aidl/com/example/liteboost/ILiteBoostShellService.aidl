package com.example.liteboost;

interface ILiteBoostShellService {
    void destroy() = 16777114;
    String setAnimationScales(float windowScale, float transitionScale, float animatorScale) = 1;
    String setPackageEnabled(String packageName, boolean enabled) = 2;
    String clearAppCache(String packageName) = 3;
}
