package com.hamburgueria.service;

import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.Store;
import com.hamburgueria.domain.StoreInvite;
import com.hamburgueria.domain.StoreInviteStatus;
import com.hamburgueria.domain.StoreMembership;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.StoreInviteRepository;
import com.hamburgueria.repository.StoreMembershipRepository;
import com.hamburgueria.repository.StoreRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.validation.EmailAddresses;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.StoreInviteDtos;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-time store-admin invitations. Possession of the invite link is the only
 * proof of mailbox control; there is no separate e-mail verification step.
 */
@Service
public class StoreInviteService {

    static final String GENERIC_ACCEPT = "Não foi possível aceitar o convite.";
    static final String GENERIC_CREATE = "Não foi possível criar o convite para este e-mail.";
    static final int MIN_PASSWORD_LENGTH = AdminAccountService.MIN_PASSWORD_LENGTH;
    static final int MAX_PASSWORD_LENGTH = AdminAccountService.MAX_PASSWORD_LENGTH;

    private static final Logger log = LoggerFactory.getLogger(StoreInviteService.class);

    private final StoreRepository storeRepository;
    private final StoreInviteRepository storeInviteRepository;
    private final StoreMembershipRepository storeMembershipRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final int ttlDays;
    private final String publicAppUrl;

    public StoreInviteService(
            StoreRepository storeRepository,
            StoreInviteRepository storeInviteRepository,
            StoreMembershipRepository storeMembershipRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            Clock clock,
            @Value("${app.invites.ttl-days}") int ttlDays,
            @Value("${app.public-app-url}") String publicAppUrl) {
        this.storeRepository = storeRepository;
        this.storeInviteRepository = storeInviteRepository;
        this.storeMembershipRepository = storeMembershipRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.ttlDays = ttlDays < 1 ? 7 : ttlDays;
        this.publicAppUrl = publicAppUrl == null ? "" : publicAppUrl.trim().replaceAll("/+$", "");
    }

    @Transactional
    public StoreInviteDtos.Created create(Long storeId, String rawEmail, Long createdByUserId) {
        Store store = requireStore(storeId);
        String email = EmailAddresses.requireValid(rawEmail);
        User existing = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (existing != null && existing.getRole() != Role.STORE_ADMIN) {
            throw new ApiException(400, GENERIC_CREATE);
        }
        if (existing != null && storeMembershipRepository.existsByStoreIdAndUserId(store.getId(), existing.getId())) {
            throw new ApiException(409, "Este e-mail já possui acesso a esta loja");
        }
        Instant now = clock.instant();
        storeInviteRepository.revokeActiveByStoreAndEmail(store.getId(), email, now);
        String token = StoreInviteTokens.generate();
        StoreInvite invite = new StoreInvite();
        invite.setStore(store);
        invite.setEmail(email);
        invite.setTokenHash(StoreInviteTokens.hash(token));
        if (createdByUserId != null) {
            userRepository.findById(createdByUserId).ifPresent(invite::setCreatedBy);
        }
        invite.setCreatedAt(now);
        invite.setExpiresAt(now.plus(ttlDays, ChronoUnit.DAYS));
        try {
            storeInviteRepository.saveAndFlush(invite);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(409, "Já existe um convite ativo para este e-mail");
        }
        log.info("Store invite created inviteId={} storeId={}", invite.getId(), store.getId());
        return new StoreInviteDtos.Created(
                invite.getId(),
                invite.getEmail(),
                invite.getCreatedAt(),
                invite.getExpiresAt(),
                StoreInviteStatus.PENDING,
                publicAppUrl + "/convite/aceitar?token=" + token);
    }

    @Transactional(readOnly = true)
    public List<StoreInviteDtos.Summary> list(Long storeId) {
        requireStore(storeId);
        Instant now = clock.instant();
        return storeInviteRepository.findByStore_IdOrderByCreatedAtDesc(storeId).stream()
                .map(invite -> toSummary(invite, now))
                .toList();
    }

    @Transactional
    public void revoke(Long storeId, Long inviteId) {
        requireStore(storeId);
        StoreInvite invite = storeInviteRepository
                .findByIdAndStore_Id(inviteId, storeId)
                .orElseThrow(() -> new ApiException(404, "Convite não encontrado"));
        if (invite.getUsedAt() != null) {
            throw new ApiException(400, "Este convite já foi utilizado");
        }
        if (invite.getRevokedAt() == null) {
            invite.setRevokedAt(clock.instant());
            storeInviteRepository.saveAndFlush(invite);
            log.info("Store invite revoked inviteId={} storeId={}", invite.getId(), storeId);
        }
    }

    @Transactional(readOnly = true)
    public StoreInviteDtos.Validation validate(String token) {
        StoreInvite invite = findByToken(token);
        if (invite == null) {
            return new StoreInviteDtos.Validation(null, null, null);
        }
        StoreInviteStatus status = statusOf(invite, clock.instant());
        if (status != StoreInviteStatus.PENDING) {
            return new StoreInviteDtos.Validation(status, null, null);
        }
        return new StoreInviteDtos.Validation(status, invite.getEmail(), invite.getStore().getTradeName());
    }

    @Transactional
    public StoreInviteDtos.Accepted accept(String token, String password) {
        requirePassword(password);
        StoreInvite invite = lockByToken(token);
        if (invite == null) {
            throw new ApiException(400, GENERIC_ACCEPT);
        }
        StoreInviteStatus status = statusOf(invite, clock.instant());
        if (status == StoreInviteStatus.EXPIRED) {
            throw new ApiException(400, "Este convite expirou");
        }
        if (status == StoreInviteStatus.USED) {
            throw new ApiException(400, "Este convite já foi utilizado");
        }
        if (status == StoreInviteStatus.REVOKED) {
            throw new ApiException(400, "Este convite foi revogado");
        }
        User user = userRepository.findByEmailIgnoreCase(invite.getEmail()).orElse(null);
        boolean createdAccount = false;
        if (user == null) {
            user = new User();
            user.setEmail(invite.getEmail());
            user.setPasswordHash(passwordEncoder.encode(password));
            user.setRole(Role.STORE_ADMIN);
            user.setEnabled(true);
            user.setTokenVersion(0);
            try {
                user = userRepository.saveAndFlush(user);
                createdAccount = true;
            } catch (DataIntegrityViolationException ex) {
                user = userRepository
                        .findByEmailIgnoreCase(invite.getEmail())
                        .orElseThrow(() -> new ApiException(400, GENERIC_ACCEPT));
                createdAccount = false;
            }
        }
        if (user.getRole() != Role.STORE_ADMIN || !user.isEnabled()) {
            throw new ApiException(400, GENERIC_ACCEPT);
        }
        if (!createdAccount && !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(400, "Senha incorreta");
        }
        if (!storeMembershipRepository.existsByStoreIdAndUserId(invite.getStore().getId(), user.getId())) {
            try {
                StoreMembership membership = new StoreMembership();
                membership.setUser(user);
                membership.setStore(invite.getStore());
                storeMembershipRepository.saveAndFlush(membership);
            } catch (DataIntegrityViolationException ignored) {
                // another accepted request already created the same membership
            }
        }
        invite.setUsedAt(clock.instant());
        storeInviteRepository.saveAndFlush(invite);
        log.info("Store invite accepted inviteId={} storeId={}", invite.getId(), invite.getStore().getId());
        return new StoreInviteDtos.Accepted(user.getEmail(), invite.getStore().getSlug(), createdAccount);
    }

    private StoreInvite findByToken(String token) {
        String hash = hashOrNull(token);
        if (hash == null) {
            return null;
        }
        return storeInviteRepository.findByTokenHash(hash).orElse(null);
    }

    private StoreInvite lockByToken(String token) {
        String hash = hashOrNull(token);
        if (hash == null) {
            return null;
        }
        return storeInviteRepository.lockByTokenHash(hash).orElse(null);
    }

    private static String hashOrNull(String token) {
        if (token == null || token.isBlank() || token.length() > 128) {
            return null;
        }
        return StoreInviteTokens.hash(token.trim());
    }

    private Store requireStore(Long storeId) {
        if (storeId == null || storeId <= 0) {
            throw new ApiException(404, "Loja não encontrada");
        }
        return storeRepository.findById(storeId).orElseThrow(() -> new ApiException(404, "Loja não encontrada"));
    }

    private static void requirePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new ApiException(400, "A senha deve ter pelo menos " + MIN_PASSWORD_LENGTH + " caracteres");
        }
        if (password.length() > MAX_PASSWORD_LENGTH) {
            throw new ApiException(400, "A senha deve ter no máximo " + MAX_PASSWORD_LENGTH + " caracteres");
        }
    }

    static StoreInviteStatus statusOf(StoreInvite invite, Instant now) {
        if (invite.getUsedAt() != null) {
            return StoreInviteStatus.USED;
        }
        if (invite.getRevokedAt() != null) {
            return StoreInviteStatus.REVOKED;
        }
        if (!invite.getExpiresAt().isAfter(now)) {
            return StoreInviteStatus.EXPIRED;
        }
        return StoreInviteStatus.PENDING;
    }

    private static StoreInviteDtos.Summary toSummary(StoreInvite invite, Instant now) {
        return new StoreInviteDtos.Summary(
                invite.getId(),
                invite.getEmail(),
                invite.getCreatedAt(),
                invite.getExpiresAt(),
                invite.getUsedAt(),
                invite.getRevokedAt(),
                statusOf(invite, now));
    }
}