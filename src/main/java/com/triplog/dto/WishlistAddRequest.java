package com.triplog.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class WishlistAddRequest {
    private String placeId;
    private String userMemo;
    private Boolean isAiSuggested;
}
