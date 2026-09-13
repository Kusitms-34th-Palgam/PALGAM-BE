package com.palgam.domain.collection;

import lombok.*;

import jakarta.persistence.*;

/** Python 수집기와 공유하는 수집 채널의 닫힌 분류 목록. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "channel")
public class Channel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", length = 50, nullable = false, unique = true)
    private String code;

    @Column(name = "name", length = 100, nullable = false, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 20, nullable = false)
    private ChannelType type;

    public Channel(String code, String name, ChannelType type) {
        this.code = code;
        this.name = name;
        this.type = type;
    }
}
