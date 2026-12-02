package com.recipi.user;

import com.recipi.common.ApiException;
import com.recipi.common.ErrorCode;
import com.recipi.user.dto.MeResponse;
import com.recipi.user.dto.ProfileResponse;
import com.recipi.user.dto.SearchResponse;
import com.recipi.user.dto.UpdateMeRequest;
import com.recipi.user.dto.UserSummary;
import java.time.Clock;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The caller's own account, other users' profiles, and user search. */
@Service
public class ProfileService {

    public static final int SEARCH_MAX = 20;
    static final Pattern SEARCH_QUERY = Pattern.compile("^[a-z0-9_]{1,20}$");

    private final UserRepository users;
    private final Clock clock;

    public ProfileService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MeResponse me(UUID userId) {
        return toMe(load(userId));
    }

    /** Updates only the caller's own row; there is no endpoint to change anyone else. */
    @Transactional
    public MeResponse updateMe(UUID userId, UpdateMeRequest request) {
        if (request.avatarMediaId() != null) {
            // TODO(M03): accept avatarMediaId (owned, AVATAR, READY).
            throw ApiException.validation("avatarMediaId", "is not supported yet");
        }
        User user = load(userId);
        user.updateProfile(request.displayName(), request.bio(), clock.instant());
        return toMe(user);
    }

    @Transactional(readOnly = true)
    public ProfileResponse profile(UUID viewerId, String username) {
        User user =
                users.findByUsername(Usernames.normalize(username))
                        .orElseThrow(ApiException::notFound);
        boolean isSelf = user.getId().equals(viewerId);
        return new ProfileResponse(
                new ProfileResponse.ProfileUser(
                        user.getId().toString(),
                        user.getUsername(),
                        user.getDisplayName(),
                        user.getBio(),
                        avatarUrl(user),
                        user.getCreatedAt()),
                // TODO(M04/M06/M07): real followers, following, made and toMake counts.
                new ProfileResponse.Counts(0, 0, 0, 0),
                // TODO(M07): isFollowing, followsYou and canMessage from follows.
                new ProfileResponse.Viewer(isSelf, false, false, false));
    }

    @Transactional(readOnly = true)
    public SearchResponse search(String rawQuery, Integer limit) {
        String query = rawQuery == null ? "" : rawQuery.strip().toLowerCase(Locale.ROOT);
        if (!SEARCH_QUERY.matcher(query).matches()) {
            throw ApiException.validation("q", "must match ^[a-z0-9_]{1,20}$");
        }
        int size = limit == null ? SEARCH_MAX : Math.max(1, Math.min(SEARCH_MAX, limit));
        String pattern = query.replace("\\", "\\\\").replace("_", "\\_") + "%";
        return new SearchResponse(
                users.searchByUsernamePrefix(pattern, size).stream()
                        // TODO(M07): viewerIsFollowing from follows.
                        .map(u ->
                                new UserSummary(
                                        u.getId().toString(),
                                        u.getUsername(),
                                        u.getDisplayName(),
                                        avatarUrl(u),
                                        false))
                        .toList());
    }

    public static MeResponse toMe(User user) {
        return new MeResponse(
                user.getId().toString(),
                user.getEmail(),
                user.getUsername(),
                user.getDisplayName(),
                user.getBio(),
                null,
                user.getCreatedAt());
    }

    private static String avatarUrl(User user) {
        return null; // TODO(M03): thumb URL of the avatar media.
    }

    private User load(UUID userId) {
        return users.findById(userId)
                .orElseThrow(
                        () -> new ApiException(ErrorCode.UNAUTHENTICATED, "Log in to continue."));
    }
}
