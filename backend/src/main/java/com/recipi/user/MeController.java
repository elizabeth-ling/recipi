package com.recipi.user;

import com.recipi.auth.CurrentUser;
import com.recipi.user.dto.MeResponse;
import com.recipi.user.dto.UpdateMeRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final ProfileService profiles;

    public MeController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping
    public MeResponse get() {
        return profiles.me(CurrentUser.id());
    }

    @PatchMapping
    public MeResponse update(@Valid @RequestBody UpdateMeRequest request) {
        return profiles.updateMe(CurrentUser.id(), request);
    }
}
