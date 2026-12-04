package com.wellsfargo.nexuspay.service;

import com.wellsfargo.nexuspay.domain.IdempotencyRecord;
import com.wellsfargo.nexuspay.domain.IdempotencyStatus;
import com.wellsfargo.nexuspay.repository.IdempotencyRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;

@Service
public class IdempotencyService {
    private final IdempotencyRepository repository;

    public IdempotencyService(IdempotencyRepository repository) { this.repository = repository; }

    public String computeHash(String method, String path, String body) {
        try {
            String raw = method.toUpperCase() + ":" + path + ":" + (body != null ? body : "");
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                String value = Integer.toHexString(0xff & b);
                if (value.length() == 1) hex.append('0');
                hex.append(value);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    public static class LockResult {
        public final boolean isDuplicate;
        public final boolean isProcessing;
        public final Integer cachedResponseCode;
        public final String cachedResponseBody;
        public LockResult(boolean isDuplicate, boolean isProcessing, Integer cachedResponseCode, String cachedResponseBody) {
            this.isDuplicate = isDuplicate;
            this.isProcessing = isProcessing;
            this.cachedResponseCode = cachedResponseCode;
            this.cachedResponseBody = cachedResponseBody;
        }
    }

    // The unique database key arbitrates concurrent requests across instances.
    // Keep acquisition outside a larger transaction so a losing insert can roll back
    // before the winning record is read.
    public synchronized LockResult acquireLock(String key, String requestHash, long timeoutMs) {
        long now = System.currentTimeMillis();
        Optional<IdempotencyRecord> opt = repository.findById(key);
        if (opt.isPresent()) {
            IdempotencyRecord rec = opt.get();
            if (!rec.getRequestHash().equals(requestHash))
                throw new IllegalArgumentException("422: Idempotency payload mismatch for key " + key);
            if (rec.getStatus() == IdempotencyStatus.PROCESSING) {
                if (rec.getLockExpiresAt() > now) return new LockResult(true, true, null, null);
                rec.setLockExpiresAt(now + timeoutMs);
                repository.saveAndFlush(rec);
                return new LockResult(false, false, null, null);
            }
            return new LockResult(true, false, rec.getResponseCode(), rec.getResponseBody());
        }

        IdempotencyRecord newRec = new IdempotencyRecord(key, requestHash, IdempotencyStatus.PROCESSING, 0, "", now + timeoutMs);
        try {
            repository.saveAndFlush(newRec);
            return new LockResult(false, false, null, null);
        } catch (DataIntegrityViolationException | ObjectOptimisticLockingFailureException e) {
            // A competing request inserted this key. Its unique-key transaction
            // committed before this failed insert returned.
            return inspectExistingLock(key, requestHash);
        }
    }

    @Transactional(readOnly = true)
    public LockResult inspectExistingLock(String key, String requestHash) {
        IdempotencyRecord rec = repository.findById(key)
                .orElseThrow(() -> new IllegalStateException("Idempotency record missing after concurrent insert"));
        if (!rec.getRequestHash().equals(requestHash))
            throw new IllegalArgumentException("422: Idempotency payload mismatch for key " + key);
        if (rec.getStatus() == IdempotencyStatus.PROCESSING) return new LockResult(true, true, null, null);
        return new LockResult(true, false, rec.getResponseCode(), rec.getResponseBody());
    }

    @Transactional
    public synchronized void resolveLock(String key, int responseCode, String responseBody) {
        repository.findById(key).ifPresent(rec -> {
            rec.setStatus(IdempotencyStatus.RESOLVED);
            rec.setResponseCode(responseCode);
            rec.setResponseBody(responseBody);
            repository.save(rec);
        });
    }

    @Transactional
    public synchronized void releaseLock(String key) { repository.deleteById(key); }
}
