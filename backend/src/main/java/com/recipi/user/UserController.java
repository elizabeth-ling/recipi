package com.recipi.user;

import com.recipi.auth.CurrentUser;
import com.recipi.user.dto.ProfileResponse;
import com.recipi.user.dto.SearchResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final ProfileService profiles;

    public UserController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/search")
    public SearchResponse search(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "limit", required = false) Integer limit) {
        return profiles.search(q, limit);
    }

    @GetMapping("/{username}")
    public ProfileResponse profile(@PathVariable String username) {
        return profiles.profile(CurrentUser.id(), username);
    }
}
