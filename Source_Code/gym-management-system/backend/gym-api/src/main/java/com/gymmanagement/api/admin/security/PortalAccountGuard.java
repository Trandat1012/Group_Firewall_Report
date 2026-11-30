package com.gymmanagement.api.admin.security;

import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.shared.cache.AdminLookupCache;
import com.gymmanagement.api.shared.cache.AdminLookupCache.AccountSnapshot;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class PortalAccountGuard implements WebMvcConfigurer {
    private final AppUserRepository accounts;
    private final AdminLookupCache lookupCache;

    public PortalAccountGuard(AppUserRepository accounts) {
        this(accounts, (AdminLookupCache) null);
    }

    @Autowired
    public PortalAccountGuard(AppUserRepository accounts, ObjectProvider<AdminLookupCache> lookupCacheProvider) {
        this(accounts, lookupCacheProvider == null ? null : lookupCacheProvider.getIfAvailable());
    }

    private PortalAccountGuard(AppUserRepository accounts, AdminLookupCache lookupCache) {
        this.accounts = accounts;
        this.lookupCache = lookupCache;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
                var authentication = SecurityContextHolder.getContext().getAuthentication();
                if (authentication == null || !(authentication.getPrincipal() instanceof GymApiPrincipal principal)) return true;
                UUID accountId = UUID.fromString(principal.id());
                AccountSnapshot account = loadSnapshot(accountId);
                if (account == null || !account.enabled() || account.locked()
                        || account.credentialVersion() != principal.credentialVersion()
                        || !account.role().name().equals(principal.role())) {
                    if (lookupCache != null) lookupCache.evictAccount(accountId);
                    SecurityContextHolder.clearContext();
                    var session = request.getSession(false);
                    if (session != null) session.invalidate();
                    response.sendRedirect(request.getContextPath() + "/login?expired");
                    return false;
                }
                if (account.role() == UserRole.RECEPTIONIST && account.mustChangePassword()
                        && !"/staff/change-password".equals(request.getRequestURI().substring(request.getContextPath().length()))) {
                    response.sendRedirect(request.getContextPath() + "/staff/change-password");
                    return false;
                }
                return true;
            }
        }).addPathPatterns("/admin", "/admin/**", "/staff", "/staff/**");
    }

    private AccountSnapshot loadSnapshot(UUID accountId) {
        if (lookupCache != null) {
            return lookupCache.getOrLoadAccount(accountId, () -> accounts.findById(accountId).orElse(null));
        }
        var acc = accounts.findById(accountId).orElse(null);
        return acc == null ? null : new AccountSnapshot(
                acc.isEnabled(), acc.isLocked(), acc.getCredentialVersion(), acc.getRole(), acc.isMustChangePassword());
    }
}
