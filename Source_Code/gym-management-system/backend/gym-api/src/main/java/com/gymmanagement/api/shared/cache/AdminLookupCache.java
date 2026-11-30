package com.gymmanagement.api.shared.cache;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.trainer.dto.TrainerOption;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

@Component
public class AdminLookupCache {
    private static final long ACCOUNT_TTL_NANOS = Duration.ofSeconds(30).toNanos();
    private static final long TRAINER_OPTIONS_TTL_NANOS = Duration.ofSeconds(60).toNanos();

    private final ConcurrentHashMap<UUID, CacheEntry<AccountSnapshot>> accountCache = new ConcurrentHashMap<>();
    private volatile CacheEntry<List<TrainerOption>> trainerOptionsEntry;

    public AccountSnapshot getOrLoadAccount(UUID accountId, Supplier<AppUser> loader) {
        long now = System.nanoTime();
        CacheEntry<AccountSnapshot> cached = accountCache.get(accountId);
        if (cached != null && now - cached.createdAtNanos() < ACCOUNT_TTL_NANOS) {
            return cached.value();
        }
        AppUser user = loader.get();
        if (user == null) {
            accountCache.remove(accountId);
            return null;
        }
        AccountSnapshot snapshot = new AccountSnapshot(
                user.isEnabled(),
                user.isLocked(),
                user.getCredentialVersion(),
                user.getRole(),
                user.isMustChangePassword());
        accountCache.put(accountId, new CacheEntry<>(snapshot, now));
        return snapshot;
    }

    public void evictAccount(UUID accountId) {
        if (accountId != null) {
            accountCache.remove(accountId);
        }
    }

    public List<TrainerOption> getOrLoadTrainerOptions(Supplier<List<TrainerOption>> loader) {
        long now = System.nanoTime();
        CacheEntry<List<TrainerOption>> current = trainerOptionsEntry;
        if (current != null && now - current.createdAtNanos() < TRAINER_OPTIONS_TTL_NANOS) {
            return current.value();
        }
        List<TrainerOption> loaded = List.copyOf(loader.get());
        trainerOptionsEntry = new CacheEntry<>(loaded, now);
        return loaded;
    }

    public void evictTrainerOptions() {
        trainerOptionsEntry = null;
    }

    public void clearAll() {
        accountCache.clear();
        trainerOptionsEntry = null;
    }

    public record AccountSnapshot(
            boolean enabled,
            boolean locked,
            long credentialVersion,
            UserRole role,
            boolean mustChangePassword) {
    }

    private record CacheEntry<T>(T value, long createdAtNanos) {
    }
}
