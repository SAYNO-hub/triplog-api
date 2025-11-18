package com.triplog.domain.tripnote.docs;

import com.triplog.dto.photo.PhotoListResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

public final class TripnoteApiDocs {

    private TripnoteApiDocs() {}

    // =============== 공통 태그 ===============
    @Documented
    @Target(TYPE)
    @Retention(RUNTIME)
    @Tag(
            name = "Tripnotes",
            description = "AI 기반 여행 일지(트립노트) 생성 및 조회 API"
    )
    public @interface TripnoteTag {}


    // =============== 개별 엔드포인트 ===============
    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "내 트립노트 목록 조회",
            description = """
                사용자가 작성한 모든 트립노트를 페이지 단위로 조회합니다.
                                
                - content: 카드 리스트
                - page, size: 페이지네이션
                """,
            parameters = {
                    @Parameter(name = "page", description = "페이지 번호 (0부터 시작)", example = "0"),
                    @Parameter(name = "size", description = "페이지 크기", example = "6"),
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "조회 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Tripnote List Example",
                                            value = """
                                            {
                                              "content": [
                                                {
                                                  "tripnote": {
                                                    "tripnoteId": 1,
                                                    "tDate": "2025-11-02",
                                                    "title": "2025.11.02",
                                                    "content": "오늘은 제주도에서 힐링하는 하루...",
                                                    "trip": {
                                                      "tripId": 3,
                                                      "title": "제주도 힐링 여행"
                                                    }
                                                  },
                                                  "coverPhotoUrl": "https://s3.../cover.jpg",
                                                  "photoCount": 4,
                                                  "createdAt": "2025-11-04T10:00:00"
                                                }
                                              ],
                                              "page": 0,
                                              "size": 6,
                                              "totalElements": 13,
                                              "totalPages": 3,
                                              "hasNext": true
                                            }
                                            """
                                    )
                            )
                    )
            }
    )
    public @interface GetMyTripnotes {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "특정 트립노트 상세 조회",
            description = """
                특정 트립노트의 상세 내용을 조회합니다.
                                
                - 여행 제목
                - AI 내용
                - 사진 리스트 (cover 포함)
                """,
            parameters = {
                    @Parameter(
                            name = "noteId",
                            description = "트립노트 ID",
                            required = true,
                            example = "1"
                    )
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "조회 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "Tripnote Detail Example",
                                            value = """
                                            {
                                              "tripnote": {
                                                "tripnoteId": 1,
                                                "tDate": "2025-11-02",
                                                "content": "오늘은 제주도에서 힐링하는 하루...",
                                                "trip": {
                                                  "tripId": 3,
                                                  "title": "제주도 힐링 여행"
                                                },
                                                "photos": [
                                                  {
                                                    "photoId": 10,
                                                    "photoUrl": "https://s3/.../cover.jpg",
                                                    "isCover": true,
                                                    "order": 0
                                                  }
                                                ],
                                                "createdAt": "2025-11-04T10:00:00"
                                              }
                                            }
                                            """
                                    )
                            )
                    )
            }
    )
    public @interface GetTripnoteDetail {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "AI 트립노트 생성",
            description = """
                주어진 여행(tripId) + 날짜(tDate)를 기반으로 AI가 여행 일지를 생성합니다.
                                
                - 이미 같은 날짜의 노트가 존재해도 새 노트가 누적 생성됩니다.
                - 여행의 일정(ScheduleItem)을 기반으로 방문 장소 요약을 자동 구성합니다.
                """,
            parameters = {
                    @Parameter(
                            name = "tripId",
                            description = "트립 ID",
                            required = true,
                            example = "3"
                    ),
                    @Parameter(
                            name = "tDate",
                            description = "여행 날짜 (YYYY-MM-DD)",
                            required = true,
                            example = "2025-11-02"
                    )
            },
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "AI 트립노트 생성 성공",
                            content = @Content(
                                    mediaType = "application/json",
                                    examples = @ExampleObject(
                                            name = "AI Tripnote Create Example",
                                            value = """
                                            {
                                              "noteId": 1,
                                              "tripId": 3,
                                              "tripTitle": "제주도 힐링 여행",
                                              "tDate": "2025-11-02",
                                              "content": "아침에는...",
                                              "createdAt": "2025-11-17T18:47:37",
                                              "updatedAt": "2025-11-17T18:47:38"
                                            }
                                            """
                                    )
                            )
                    )
            }
    )
    public @interface CreateTripnoteWithAI {}

    @Documented
    @Target(METHOD)
    @Retention(RUNTIME)
    @Operation(
            summary = "트립노트 사진 업로드",
            description = """
                    특정 트립노트에 여러 장의 사진을 업로드합니다.

                    - **multipart/form-data** 요청만 허용
                    - `files` 배열로 여러 파일 업로드 가능
                    - `coverIndex` 를 통해 대표 이미지(cover) 지정 (0 기반 index)
                    - 업로드 가능한 최대 파일 크기는 서버 설정에 따릅니다.
                    - 파일 크기가 너무 큰 경우 `FILE_TOO_LARGE`(413 Payload Too Large)를 반환합니다.


                    - Header `X-User-Id`: 로그인한 사용자 ID
                    - Path `noteId`: 사진을 연결할 트립노트 ID
                    - FormData `files`: 업로드할 이미지 파일 목록 (최소 1장 이상)
                    - FormData `coverIndex`(optional): 대표 이미지로 사용할 인덱스 (0 기반, 미지정 시 0번)

                    업로드된 원본 이미지는 S3에 저장되며,
                    응답으로는 업로드된 사진 리스트 정보(`PhotoListResponseDto`)를 반환합니다.
                    """
    )
    @ApiResponse(
            responseCode = "200",
            description = "사진 업로드 성공",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = PhotoListResponseDto.class)
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "잘못된 요청 (파일 없음 / 잘못된 coverIndex 등)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "401",
            description = "인증 실패 (JWT 토큰 누락 또는 유효하지 않음)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "403",
            description = "권한 없음 (본인의 트립노트가 아닌 경우)",
            content = @Content
    )
    @ApiResponse(
            responseCode = "404",
            description = "트립노트를 찾을 수 없음",
            content = @Content
    )
    public @interface UploadTripnotePhotos {}
}