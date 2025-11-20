package com.triplog.domain.tripnote.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.triplog.domain.photo.model.Photo;
import com.triplog.domain.photo.repository.PhotoRepository;
import com.triplog.domain.schedule.ScheduleItemRepository;
import com.triplog.domain.trip.Trip;
import com.triplog.domain.trip.TripRepository;
import com.triplog.domain.tripnote.model.Tripnote;
import com.triplog.domain.tripnote.model.TripnoteStatus;
import com.triplog.domain.tripnote.repository.TripnoteRepository;
import com.triplog.dto.photo.CoverPhotoResponseDto;
import com.triplog.dto.photo.PhotoResponseDto;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteDetailDto;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteSummaryDto;
import com.triplog.external.OpenAIClient;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TripnoteService {

    private final TripRepository tripRepository;
    private final ScheduleItemRepository scheduleItemRepository;
    private final TripnoteRepository tripnoteRepository;
    private final PhotoRepository photoRepository;

    private final OpenAIClient openAIClient;
    private final ObjectMapper objectMapper;

    // === System Prompt ===
    private static final String TRIPNOTE_SYSTEM_PROMPT = """
            당신은 한국어 여행 에세이 작가입니다.
            사용자가 제공한 "여행 날짜"와 "그날 방문한 장소들"을 바탕으로
            하루를 정리하는 트립노트(여행 일지)를 작성합니다.

            응답은 반드시 아래 JSON 형식 "하나의 객체"만 출력해야 합니다.
            다른 텍스트나 설명은 절대 포함하지 마세요.

            {
              "title": "2025년 11월 2일, 서울의 가을을 걷다",
              "oneLineSummary": "푸른 가을 하늘 아래 경복궁과 북촌을 걸으며 하루를 보냈다.",
              "body": "여러 문단으로 구성된 본문 텍스트. 문단 사이에는 \\n\\n 으로 줄바꿈을 표시합니다.",
              "highlightPlaces": [
                { "name": "경복궁", "description": "웅장한 궁궐과 고즈넉한 한옥의 분위기를 느낄 수 있었던 곳" },
                { "name": "북촌 한옥마을", "description": "골목골목마다 따뜻한 카페와 예쁜 한옥이 인상적이었다." }
              ]
            }

            규칙:
            - JSON 형식 그대로만 출력 (앞뒤에 ``` 같은 마크다운, 설명 문구 절대 금지)
            - body는 400~800자 정도의 자연스러운 한국어로 작성
            - 방문한 장소들의 순서를 최대한 반영해서 하루의 흐름이 느껴지도록 작성
            - 너무 과장된 광고 문구는 피하고, 실제 여행을 다녀온 듯한 자연스러운 톤으로 작성
            - highlightPlaces에는 특히 인상 깊었던 장소 2~4곳만 넣으세요.
            """;

    // === 조회용 ===
    @Transactional(readOnly = true)
    public Page<TripnoteSummaryDto> getMyTripnotes(Long userId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "tDate"));
        Page<Tripnote> notes = tripnoteRepository.findByUserId(userId, pageable);

        return notes.map(note -> {
            List<Photo> photos = photoRepository.findByTripnoteOrderByCreatedAtAsc(note);

            int photoCount = photos.size();

            List<Photo> sorted = photos.stream()
                    .sorted(Comparator
                            .comparing(Photo::isCover).reversed()
                            .thenComparing(Photo::getCreatedAt))
                    .toList();

            String coverUrl = sorted.stream()
                    .map(p -> p.getCoverUrl1200() != null ? p.getCoverUrl1200() : p.getOriginalUrl())
                    .findFirst()
                    .orElse(null);

            return TripnoteSummaryDto.from(note, coverUrl, photoCount);
        });
    }

    @Transactional(readOnly = true)
    public TripnoteDetailDto getTripnoteDetail(Long userId, Long noteId) {
        Tripnote note = tripnoteRepository.findByUserIdAndId(userId, noteId)
                .orElseThrow(() -> new NoSuchElementException("TRIPNOTE_NOT_FOUND"));

        return toDetailDto(note);
    }

    // === 빈 트립노트 생성 ===
    @Transactional
    public TripnoteDetailDto createDraft(Long userId, Long tripId, LocalDate tDate) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new NoSuchElementException("TRIP_NOT_FOUND"));

        if (!trip.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("TRIP_ACCESS_DENIED");
        }

        Tripnote note = Tripnote.builder()
                .user(trip.getUser())
                .trip(trip)
                .tDate(tDate)
                .content(null)                      // 아직 AI 내용 없음
                .status(TripnoteStatus.DRAFT)       // 초안 상태로 저장
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        Tripnote saved = tripnoteRepository.save(note);

        return TripnoteDetailDto.from(saved);
    }

    // === AI 트립노트 생성 ===
    @Transactional
    public TripnoteDetailDto generateTripnoteWithAI(Long userId, Long tripId, LocalDate tDate) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new NoSuchElementException("TRIP_NOT_FOUND"));

        if (!trip.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("TRIP_FORBIDDEN");
        }

        // 이미 해당 날짜의 노트가 있는지 확인 (있으면 재생성 대신 그 노트에 덮어쓰기 or 그대로 반환)
//        Tripnote note = tripnoteRepository
//                .findByTripIdAndUserIdAndTDate(tripId, userId, tDate)
//                .orElseGet(() -> tripnoteRepository.save(Tripnote.createNew(trip, trip.getUser(), tDate)));

        // 매번 새로운 트립노트 생성 (더 이상 기존 거 조회/덮어쓰기 하지 않음)
        Tripnote note = Tripnote.createNew(trip, trip.getUser(), tDate);

        List<String> visitedPlaces = getVisitedPlacesSummary(trip, tDate);
        String userPrompt = buildUserPromptForNote(trip, tDate, visitedPlaces);

        String aiResponse = openAIClient.chatCompletion(TRIPNOTE_SYSTEM_PROMPT, userPrompt);
        String jsonOnly = extractJsonObject(aiResponse);

        String content;
        try {
            var root = objectMapper.readTree(jsonOnly);

            String title = optText(root, "title");
            String oneLine = optText(root, "oneLineSummary");
            String body = optText(root, "body");

            List<java.util.Map<String, String>> highlightPlaces = Collections.emptyList();
            if (root.has("highlightPlaces") && root.get("highlightPlaces").isArray()) {
                highlightPlaces = objectMapper.convertValue(
                        root.get("highlightPlaces"),
                        new com.fasterxml.jackson.core.type.TypeReference<
                                List<java.util.Map<String, String>>>() {}
                );
            }

            // 사람이 읽기 좋은 content 조합
            content = buildReadableContent(title, oneLine, body, highlightPlaces);

        } catch (Exception e) {
            content = aiResponse;
            jsonOnly = null;
        }

        note.complete(content, jsonOnly);

        Tripnote saved = tripnoteRepository.save(note);
        return toDetailDto(saved);
    }

    @Transactional
    public CoverPhotoResponseDto changeCover(Long userId, Long noteId, Long photoId) {
        Tripnote note = tripnoteRepository.findById(noteId)
                .orElseThrow(() -> new NoSuchElementException("TRIPNOTE_NOT_FOUND"));

        if (!note.isOwner(userId)) {
            throw new IllegalArgumentException("TRIPNOTE_ACCESS_DENIED");
        }

        List<Photo> photos = photoRepository.findByTripnoteOrderByCreatedAtAsc(note);

        // 기존 커버 모두 false
        photos.forEach(Photo::unmarkCover);

        // 새 커버 설정
        Photo newCover = photos.stream()
                .filter(p -> p.getId().equals(photoId))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("PHOTO_NOT_FOUND"));

        newCover.markAsCover();

        return CoverPhotoResponseDto.of(
                noteId,
                PhotoResponseDto.from(newCover)
        );
    }

    // === 방문한 장소 요약 ===
    private List<String> getVisitedPlacesSummary(Trip trip, LocalDate tDate) {
        var items = scheduleItemRepository.findByTripOrderByVisitOrderAsc(trip);

        if (items.isEmpty()) {
            return Collections.emptyList();
        }

        return items.stream()
                .map(item -> {
                    var place = item.getPlace();
                    String name =
                            (place != null && place.getPlaceName() != null)
                                    ? place.getPlaceName()
                                    : "이름 없는 장소";

                    String category =
                            (place != null && place.getCategory() != null)
                                    ? place.getCategory()
                                    : null;

                    if (category != null && !category.isBlank()) {
                        return name + " (" + category + ") 방문";
                    }
                    return name + " 방문";
                })
                .toList();
    }

    // === User Prompt ===
    private String buildUserPromptForNote(Trip trip, LocalDate tDate, List<String> visitedPlaces) {
        String dateLine = tDate != null ? tDate.toString() : "알 수 없는 날짜";
        String placesText = visitedPlaces.isEmpty()
                ? "- (방문한 장소 정보가 부족합니다. 사용자가 나중에 직접 수정할 수 있도록 일반적인 여행 기록을 작성해주세요.)"
                : visitedPlaces.stream()
                .map(p -> "- " + p)
                .collect(Collectors.joining("\n"));

        return String.format("""
            여행 정보:
            - 여행 제목: %s
            - 여행지: %s
            - 날짜: %s

            이 날 방문한 장소 목록:
            %s

            위 정보를 바탕으로 하루를 정리하는 여행 일지인 '오늘의 트립노트'를 JSON 형식으로 한국어로 작성해주세요.
            """,
                trip.getTitle(),
                trip.getDestination() != null ? trip.getDestination() : "여행지 정보 없음",
                dateLine,
                placesText
        );
    }

    // === Helper ===
    private String extractJsonObject(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        // 혹시 못 찾으면 그냥 원문 리턴 (에러가 덜 나게)
        return text;
    }

    private String optText(JsonNode node, String field) {
        return node.has(field) && !node.get(field).isNull()
                ? node.get(field).asText()
                : "";
    }

    private String buildReadableContent(String title,
                                        String oneLineSummary,
                                        String body,
                                        List<Map<String, String>> highlightPlaces) {

        StringBuilder sb = new StringBuilder();

        if (!title.isBlank()) {
            sb.append(title).append("\n\n");
        }
        if (!oneLineSummary.isBlank()) {
            sb.append(oneLineSummary).append("\n\n");
        }
        if (!body.isBlank()) {
            sb.append(body).append("\n\n");
        }

        if (highlightPlaces != null && !highlightPlaces.isEmpty()) {
            sb.append("💡 오늘의 하이라이트 장소들\n");
            for (Map<String, String> p : highlightPlaces) {
                String name = p.getOrDefault("name", "");
                String desc = p.getOrDefault("description", "");
                sb.append("- ").append(name);
                if (!desc.isBlank()) {
                    sb.append(": ").append(desc);
                }
                sb.append("\n");
            }
        }

        return sb.toString().trim();
    }

    // === Mapper ===
    private TripnoteSummaryDto toSummaryDto(Tripnote note) {
        String preview = note.getContent();
        if (preview != null && preview.length() > 80) {
            preview = preview.substring(0, 80) + "...";
        }

        List<Photo> photos = photoRepository.findByTripnoteOrderByCreatedAtAsc(note);
        int photoCount = photos.size();

        String coverUrl = photos.stream()
                .sorted(Comparator
                        .comparing(Photo::isCover).reversed()
                        .thenComparing(Photo::getCreatedAt))
                // 우선순위: coverUrl1200 > detailUrl1024 > thumbUrl320 > originalUrl
                .map(photo -> {
                    if (photo.getCoverUrl1200() != null) return photo.getCoverUrl1200();
                    if (photo.getDetailUrl1024() != null) return photo.getDetailUrl1024();
                    if (photo.getThumbUrl320() != null) return photo.getThumbUrl320();
                    return photo.getOriginalUrl();
                })
                .findFirst()
                .orElse(null);

        return TripnoteSummaryDto.builder()
                .noteId(note.getId())
                .tDate(note.getTDate())
                .tripId(note.getTrip().getId())
                .tripTitle(note.getTrip().getTitle())
                .contentPreview(preview)
                .coverPhotoUrl(coverUrl)
                .photoCount(photoCount)
                .createdAt(note.getCreatedAt())
                .build();
    }

    private TripnoteDetailDto toDetailDto(Tripnote note) {
        return TripnoteDetailDto.builder()
                .noteId(note.getId())
                .tDate(note.getTDate())
                .tripId(note.getTrip().getId())
                .tripTitle(note.getTrip().getTitle())
                .content(note.getContent())
                .createdAt(note.getCreatedAt())
                .updatedAt(note.getUpdatedAt())
                .build();
    }
}