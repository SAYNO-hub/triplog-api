package com.triplog.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class S3ImageUploadUtil {

    private final S3Client s3Client;

    @Value("${aws.s3.bucket-name}")
    private String bucketName;

    @Value("${aws.s3.region}")
    private String region;

    @Value("${aws.s3.base-url}")
    private String baseUrl;


    /**
     * 이미지를 S3에 업로드
     *
     * @param file 업로드할 파일
     * @param folder S3 폴더 경로 (예: "photos", "profile" 등)
     * @return S3에 저장된 파일의 URL
     * @throws IOException 파일 읽기 실패 시
     */
    public String uploadImage(MultipartFile file, String folder) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("업로드할 파일이 없습니다.");
        }

        String fileExtension = getFileExtension(file.getOriginalFilename());
        String fileName = generateFileName(fileExtension);
        String s3Key = folder + "/" + fileName;

        try (InputStream inputStream = file.getInputStream()) {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(s3Key)
                    .contentType(file.getContentType())
                    .build();

            s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(inputStream, file.getSize()));

            String imageUrl = generateImageUrl(s3Key);
            log.info("이미지 업로드 성공: {}", imageUrl);
            return imageUrl;

        } catch (Exception e) {
            log.error("S3 이미지 업로드 실패: {}", s3Key, e);
            throw new RuntimeException("이미지 업로드에 실패했습니다.", e);
        }
    }

    /**
     * S3에서 이미지 다운로드
     *
     * @param s3Key S3에 저장된 파일의 경로
     * @return 이미지의 바이트 배열
     */
    public byte[] downloadImage(String s3Key) {
        try {
            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(bucketName)
                    .key(s3Key)
                    .build();

            var responseBytes = s3Client.getObject(getObjectRequest,
                    software.amazon.awssdk.core.sync.ResponseTransformer.toBytes());

            byte[] imageBytes = responseBytes.asByteArray();

            log.info("이미지 다운로드 성공: {}", s3Key);
            return imageBytes;

        } catch (Exception e) {
            log.error("S3 이미지 다운로드 실패: {}", s3Key, e);
            throw new RuntimeException("이미지 다운로드에 실패했습니다.", e);
        }
    }

    /**
     * S3에서 이미지 삭제
     *
     * @param s3Key S3에 저장된 파일의 경로
     */
    public void deleteImage(String s3Key) {
        try {
            DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(s3Key)
                    .build();

            s3Client.deleteObject(deleteObjectRequest);
            log.info("이미지 삭제 성공: {}", s3Key);

        } catch (Exception e) {
            log.error("S3 이미지 삭제 실패: {}", s3Key, e);
            throw new RuntimeException("이미지 삭제에 실패했습니다.", e);
        }
    }

    /**
     * 파일 확장자 추출
     *
     * @param fileName 파일명
     * @return 파일 확장자
     */
    private String getFileExtension(String fileName) {
        if (fileName == null || fileName.lastIndexOf(".") == -1) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf("."));
    }

    /**
     * 고유한 파일명 생성
     *
     * @param fileExtension 파일 확장자
     * @return 생성된 파일명
     */
    private String generateFileName(String fileExtension) {
        return UUID.randomUUID().toString() + fileExtension;
    }

    /**
     * S3 이미지 URL 생성
     *
     * @param s3Key S3에 저장된 파일의 경로
     * @return 이미지 URL
     */
    private String generateImageUrl(String s3Key) {
        return baseUrl + "/" + s3Key;
    }

    /**
     * S3 Key로부터 원본 파일명 추출
     *
     * @param s3Key S3에 저장된 파일의 경로
     * @return 원본 파일명
     */
    public String extractFileName(String s3Key) {
        if (s3Key == null || s3Key.isEmpty()) {
            return "";
        }
        return s3Key.substring(s3Key.lastIndexOf("/") + 1);
    }

    /**
     * 이미지 전체 URL에서 S3 key(path 부분)만 추출
     *
     * ex) baseUrl = https://s3.ap-northeast-2.amazonaws.com/triplog-img
     *     url     = https://s3.ap-northeast-2.amazonaws.com/triplog-img/tripnote/original/1/uuid.jpg
     *     return  = tripnote/original/1/uuid.jpg
     */
    public String extractKeyFromUrl(String url) {
        if (url == null || url.isEmpty()) {
            return "";
        }
        String prefix = baseUrl + "/";
        if (url.startsWith(prefix)) {
            return url.substring(prefix.length());
        }
        // 혹시 baseUrl이 바뀌었거나 상대경로로 들어온 경우를 방어
        return url;
    }

    /**
     * 바이트 배열 데이터를 S3에 업로드
     *
     * <p>이미지를 MultipartFile 형태가 아닌, 리사이징된 byte[] 형태로 바로 업로드할 때 사용됩니다.</p>
     *
     * @param bytes        업로드할 이미지의 바이트 배열
     * @param contentType  이미지 MIME 타입 (image/png, image/jpeg 등)
     * @param folder       S3 내 저장 폴더 경로 (예: "tripnote/cover/1")
     * @param fileName     저장될 파일명 (이미 UUID 등이 포함되어 있어야 함)
     * @return 업로드된 이미지의 전체 S3 URL
     */
    public String uploadBytes(byte[] bytes, String contentType, String folder, String fileName) {
        String s3Key = folder + "/" + fileName;

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .contentType(contentType)
                .build();

        s3Client.putObject(putObjectRequest, RequestBody.fromBytes(bytes));

        String imageUrl = generateImageUrl(s3Key);
        log.info("이미지 업로드 성공(bytes): {}", imageUrl);
        return imageUrl;
    }
}
