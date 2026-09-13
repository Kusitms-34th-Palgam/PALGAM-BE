package com.palgam.domain.collection;

import lombok.*;

import jakarta.persistence.*;
/** Block 근거가 수집된 채널의 종류. */
public enum ChannelType {
    SOCIAL,
    COMMUNITY,
    CROWDFUNDING,
    COMMERCE,
    NEWS,
    AWARD,
    EXHIBITION,
    SEARCH
}
