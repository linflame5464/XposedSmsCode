package com.linflame.xposedsmscode.feature.scope;

import com.linflame.xposedsmscode.core.constant.ModulePlatform;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Each binding gets a new session. Late callbacks must not restore a previous scope. */
final class ScopeSession<T> {
    private T owner;
    private List<String> packages = Collections.emptyList();

    synchronized void bind(T service) {
        owner = service;
        packages = Collections.emptyList();
    }

    synchronized void died(T service) {
        if (owner == service) bind(null);
    }

    synchronized boolean accepts(T service, int api) {
        return service != null && owner == service && ModulePlatform.supportsRuntimeApi(api);
    }

    synchronized boolean update(T service, int api, List<String> scope) {
        if (!accepts(service, api) || scope == null) return false;
        packages = Collections.unmodifiableList(new ArrayList<>(scope));
        return true;
    }

    synchronized List<String> snapshot() {
        return packages;
    }
}
