package com.sefaunal.cineverse.actor;

import com.sefaunal.cineverse.media.ImageUrls;

public record ActorResponse(String id, String name, Gender gender, String photoUrl) {

    public static ActorResponse of(Actor actor) {
        return new ActorResponse(actor.id(), actor.name(), actor.gender(), ImageUrls.of(actor.photoImage()));
    }
}
