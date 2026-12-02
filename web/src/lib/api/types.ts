// Mirrors 03-api-contract.md. Keep in sync with the backend DTOs.

export interface Media {
  id: string;
  status: "PENDING" | "READY" | "FAILED";
  url: string | null;
  thumbUrl: string | null;
  width: number | null;
  height: number | null;
}

/** GET /api/me and the `user` of auth responses. */
export interface Me {
  id: string;
  email: string;
  username: string;
  displayName: string;
  bio: string;
  avatar: Media | null;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  expiresIn: number;
  user: Me;
}

export interface SignupRequest {
  email: string;
  username: string;
  displayName: string;
  password: string;
}

export interface LoginRequest {
  login: string;
  password: string;
}

export interface UpdateMeRequest {
  displayName?: string;
  bio?: string;
}

export interface UserSummary {
  id: string;
  username: string;
  displayName: string;
  avatarUrl: string | null;
}

export interface Profile {
  user: {
    id: string;
    username: string;
    displayName: string;
    bio: string;
    avatarUrl: string | null;
    createdAt: string;
  };
  counts: { followers: number; following: number; made: number; toMake: number };
  viewer: { isSelf: boolean; isFollowing: boolean; followsYou: boolean; canMessage: boolean };
}
