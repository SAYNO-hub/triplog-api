package com.triplog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "위시리스트 메모 수정 요청")
public class WishlistUpdateMemoRequest {

    @Schema(
        description = "수정할 메모 내용",
        example = "저녁 7시에 방문 예정",
        required = true
    )
    private String memo;
}
