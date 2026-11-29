package com.school;

import com.google.gson.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;

public class ApiClient {

    private static final String BASE_URL = "http://localhost:8080/api";
    private static final HttpClient client = HttpClient.newHttpClient();
    private static final Gson gson = new Gson();

    // 로그인 성공 시 발급받은 JWT 토큰 보관
    private static String jwtToken = null;

    // 로그인된 회원 정보 보관용 DTO
    public static class MemberDto {
        public Long memberId;
        public String studentId;
        public String password;
        public String name;
        public String role;
    }

    // 로그아웃 시 토큰 초기화
    public static void logout() {
        jwtToken = null;
    }

    // 1. 회원가입 (POST /api/users/signup)
    public static boolean registerMember(String studentId, String password, String name) throws Exception {
        JsonObject json = new JsonObject();
        json.addProperty("studentId", studentId);
        json.addProperty("password", password);
        json.addProperty("name", name);

        HttpResponse<String> res = sendPost("/users/signup", json.toString(), false);
        return res.statusCode() == 200 || res.statusCode() == 201;
    }

    // 2. 로그인 및 JWT 토큰 발급 (POST /api/users/login)
    public static MemberDto login(String studentId, String password) throws Exception {
        JsonObject json = new JsonObject();
        json.addProperty("studentId", studentId);
        json.addProperty("password", password);

        HttpResponse<String> res = sendPost("/users/login", json.toString(), false);
        if (res.statusCode() != 200) return null;

        String body = res.body() == null ? "" : res.body().trim();
        String token = null;
        MemberDto dto = new MemberDto();
        dto.memberId = 0L;
        dto.studentId = studentId;
        dto.name = studentId;
        dto.role = "STUDENT";

        // 응답이 JSON 객체인 경우와 순수 토큰 문자열인 경우 모두 대응
        if (body.startsWith("{")) {
            JsonObject obj = JsonParser.parseString(body).getAsJsonObject();
            if (obj.has("token")) token = getStr(obj, "token");
            else if (obj.has("accessToken")) token = getStr(obj, "accessToken");
            else if (obj.has("jwt")) token = getStr(obj, "jwt");

            if (obj.has("memberId") && !obj.get("memberId").isJsonNull()) {
                dto.memberId = obj.get("memberId").getAsLong();
            }
            if (obj.has("name") && !obj.get("name").isJsonNull()) {
                dto.name = getStr(obj, "name");
            }
            if (obj.has("role") && !obj.get("role").isJsonNull()) {
                dto.role = getStr(obj, "role");
            }
        } else if (!body.isEmpty()) {
            token = body.replace("\"", "");
        }

        if (token == null || token.isEmpty()) return null;
        jwtToken = token;

        // JWT 페이로드에서 role 및 sub(학번) 보완 추출
        JsonObject payload = decodeJwtPayload(token);
        if (payload != null) {
            if (payload.has("role") && !payload.get("role").isJsonNull()) {
                dto.role = getStr(payload, "role").replace("ROLE_", "");
            }
            if (payload.has("sub") && !payload.get("sub").isJsonNull()) {
                dto.studentId = getStr(payload, "sub");
            }
        }
        return dto;
    }

    // 3. 전체 민원 목록 불러오기 (GET /api/complaints)
    public static List<App.ComplaintData> fetchAllComplaints() throws Exception {
        List<App.ComplaintData> list = new ArrayList<>();
        HttpResponse<String> compRes = sendGet("/complaints");
        if (compRes.statusCode() != 200) return list;

        JsonArray arr = JsonParser.parseString(compRes.body()).getAsJsonArray();
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            int complaintId = o.get("id").getAsInt();

            String buildingName = getStr(o, "buildingName");
            String roomNumber = getStr(o, "roomNumber");
            String locationStr = (buildingName + " " + roomNumber).trim();

            String title = getStr(o, "title");
            String itemStr = extractItemFromTitle(title, getStr(o, "category"));
            String reasonKr = extractReasonFromTitle(title);
            String status = toKoreanStatus(getStr(o, "status"));
            String content = getStr(o, "content");

            // 태그 조합
            StringBuilder tagSb = new StringBuilder();
            if (o.has("tags") && o.get("tags").isJsonArray()) {
                for (JsonElement t : o.getAsJsonArray("tags")) {
                    if (tagSb.length() > 0) tagSb.append(" ");
                    tagSb.append(t.getAsString());
                }
            }

            String tag = tagSb.toString();
            if (tag.isEmpty() && content.endsWith(")")) {
                int lastOpen = content.lastIndexOf(" (");
                if (lastOpen != -1) {
                    String candidate = content.substring(lastOpen + 2, content.length() - 1).trim();
                    if (candidate.contains("#")) {
                        tag = candidate;
                        content = content.substring(0, lastOpen).trim();
                    }
                }
            }

            // 첨부 이미지 ID 및 파일명 확인
            long imageId = -1L;
            String photo = "첨부된 파일 없음";
            if (o.has("images") && o.get("images").isJsonArray() && o.getAsJsonArray("images").size() > 0) {
                JsonObject firstImg = o.getAsJsonArray("images").get(0).getAsJsonObject();
                if (firstImg.has("id") && !firstImg.get("id").isJsonNull()) {
                    imageId = firstImg.get("id").getAsLong();
                }
                String fileName = getStr(firstImg, "originalFileName");
                photo = fileName.isEmpty() ? "이미지 첨부됨" : fileName;
            }

            // 공감 개수 및 관리자 답변 별도 조회
            String likes = String.valueOf(fetchSympathyCount(complaintId));
            String answer = fetchAnswerByComplaintId(complaintId);

            App.ComplaintData data = new App.ComplaintData(
                    String.valueOf(complaintId), locationStr, itemStr, reasonKr,
                    status, likes, tag, photo, content, answer
            );
            data.setImageId(imageId);
            list.add(data);
        }

        Collections.reverse(list);
        return list;
    }

    // 4. 민원 등록 (POST /api/complaints) + 사진이 있으면 이어서 업로드 (POST /api/complaints/{id}/images)
    public static boolean submitComplaint(Long memberId, String building, String room,
                                          String itemCategory, String reasonKr,
                                          String tag, String photoPath, String content) throws Exception {
        String safeBuilding = (building == null || building.isBlank()) ? "본관" : building.trim();
        String safeRoom = (room == null || room.isBlank()) ? "미지정" : room.trim();
        String safeItem = (itemCategory == null || itemCategory.isBlank()) ? "기타" : itemCategory.trim();
        String safeReason = (reasonKr == null || reasonKr.isBlank()) ? "기타/미상" : reasonKr.trim();

        JsonObject json = new JsonObject();
        json.addProperty("title", "[" + safeItem + "/" + safeReason + "] " + safeBuilding + " " + safeRoom);

        String cleanTag = (tag == null) ? "" : tag.trim();
        if (!cleanTag.isEmpty() && !cleanTag.contains("#")) {
            cleanTag = "#" + cleanTag;
        }
        String fullContent = cleanTag.isEmpty() ? content : content + " (" + cleanTag + ")";
        json.addProperty("content", fullContent);
        json.addProperty("category", toEnumCategory(safeItem));
        json.addProperty("buildingNumber", extractBuildingNumber(safeBuilding));
        json.addProperty("buildingName", safeBuilding);
        json.addProperty("roomNumber", safeRoom);

        HttpResponse<String> res = sendPost("/complaints", json.toString(), true);
        if (res.statusCode() != 200 && res.statusCode() != 201) {
            return false;
        }

        // 사진 파일이 첨부된 경우, 방금 생성된 민원 ID로 이미지 업로드 호출
        if (photoPath != null && !photoPath.isBlank() && !photoPath.equals("첨부된 파일 없음")) {
            File photoFile = new File(photoPath);
            if (photoFile.exists() && photoFile.isFile()) {
                JsonObject created = JsonParser.parseString(res.body()).getAsJsonObject();
                long complaintId = created.get("id").getAsLong();
                boolean uploaded = uploadComplaintImage(complaintId, photoFile);
                if (!uploaded) {
                    System.out.println("경고: 민원은 등록되었으나 사진 업로드에 실패했습니다.");
                }
            }
        }
        return true;
    }

    // 4-1. 민원 사진 업로드 (POST /api/complaints/{id}/images, multipart/form-data)
    private static boolean uploadComplaintImage(long complaintId, File file) throws Exception {
        String boundary = "----JavaFXBoundary" + System.currentTimeMillis();
        String mimeType = Files.probeContentType(file.toPath());
        if (mimeType == null) {
            String lower = file.getName().toLowerCase();
            mimeType = lower.endsWith(".png") ? "image/png" : "image/jpeg";
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        String header = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"images\"; filename=\"" + file.getName() + "\"\r\n"
                + "Content-Type: " + mimeType + "\r\n\r\n";
        baos.write(header.getBytes(StandardCharsets.UTF_8));
        baos.write(Files.readAllBytes(file.toPath()));
        baos.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = baseRequest("/complaints/" + complaintId + "/images", true)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(baos.toByteArray()))
                .build();

        HttpResponse<String> res = client.send(request, HttpResponse.BodyHandlers.ofString());
        return res.statusCode() == 200 || res.statusCode() == 201;
    }

    // 5. 공감 등록 (POST /api/complaints/{id}/sympathies)
    // 성공 시 null 반환, 실패 시 서버 에러 메시지 반환
    public static String postSympathy(int complaintId, int memberId) throws Exception {
        HttpResponse<String> res = sendPost("/complaints/" + complaintId + "/sympathies", "", true);
        if (res.statusCode() == 200 || res.statusCode() == 201) {
            return null;
        }
        System.out.println("공감 실패 [" + res.statusCode() + "]: " + res.body());
        try {
            JsonObject obj = JsonParser.parseString(res.body()).getAsJsonObject();
            if (obj.has("message")) return obj.get("message").getAsString();
        } catch (Exception ignored) {}
        return "공감 처리에 실패했습니다. (코드: " + res.statusCode() + ")";
    }

    // 6. 관리자 답변 등록 (POST /api/answers)
    public static boolean postAnswer(int complaintId, int adminId, String content) throws Exception {
        JsonObject json = new JsonObject();
        json.addProperty("complaintId", complaintId);
        json.addProperty("content", content);

        HttpResponse<String> res = sendPost("/answers", json.toString(), true);
        return res.statusCode() == 200 || res.statusCode() == 201;
    }

    // 7. 관리자 민원 상태 변경 (PATCH /api/admin/complaints/{id}/status?status=...)
    public static boolean updateComplaintStatus(int complaintId, String statusKr) throws Exception {
        String enumStatus = toEnumStatus(statusKr);
        HttpResponse<String> res = sendPatch("/admin/complaints/" + complaintId + "/status?status=" + enumStatus);
        return res.statusCode() == 200;
    }

    // 8. 관리자 민원 삭제 (DELETE /api/admin/complaints/{id})
    public static boolean deleteComplaint(int complaintId) throws Exception {
        HttpResponse<String> res = sendDelete("/admin/complaints/" + complaintId);
        return res.statusCode() == 200 || res.statusCode() == 204;
    }

    // 8-1. 학생 본인 민원 삭제 (DELETE /api/complaints/{id})
    public static boolean deleteMyComplaint(int complaintId) throws Exception {
        HttpResponse<String> res = sendDelete("/complaints/" + complaintId);
        return res.statusCode() == 200 || res.statusCode() == 204;
    }

    // 9. 첨부 이미지 파일 바이트 다운로드 (GET /api/images/{imageId})
    public static byte[] fetchImageBytes(long imageId) {
        if (imageId <= 0) return null;
        try {
            HttpRequest request = baseRequest("/images/" + imageId, true).GET().build();
            HttpResponse<byte[]> res = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() == 200) {
                return res.body();
            }
        } catch (Exception ignored) {}
        return null;
    }

    // --- 내부 헬퍼 메서드 ---

    private static long fetchSympathyCount(int complaintId) {
        try {
            HttpResponse<String> res = sendGet("/complaints/" + complaintId + "/sympathies/count");
            if (res.statusCode() == 200 && res.body() != null && !res.body().isEmpty()) {
                JsonObject obj = JsonParser.parseString(res.body()).getAsJsonObject();
                if (obj.has("count") && !obj.get("count").isJsonNull()) {
                    return obj.get("count").getAsLong();
                }
            }
        } catch (Exception ignored) {}
        return 0L;
    }

    private static String fetchAnswerByComplaintId(int complaintId) {
        try {
            HttpResponse<String> res = sendGet("/answers/complaint/" + complaintId);
            if (res.statusCode() == 200 && res.body() != null && !res.body().isEmpty()) {
                return getStr(JsonParser.parseString(res.body()).getAsJsonObject(), "content");
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static HttpRequest.Builder baseRequest(String path, boolean withAuth) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path));
        if (withAuth && jwtToken != null && !jwtToken.isEmpty()) {
            builder.header("Authorization", "Bearer " + jwtToken);
        }
        return builder;
    }

    private static HttpResponse<String> sendGet(String path) throws Exception {
        HttpRequest request = baseRequest(path, true).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> sendPost(String path, String jsonBody, boolean withAuth) throws Exception {
        HttpRequest.Builder builder = baseRequest(path, withAuth);
        if (jsonBody != null && !jsonBody.isEmpty()) {
            builder.header("Content-Type", "application/json")
                   .POST(HttpRequest.BodyPublishers.ofString(jsonBody));
        } else {
            builder.POST(HttpRequest.BodyPublishers.noBody());
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> sendPatch(String path) throws Exception {
        HttpRequest request = baseRequest(path, true)
                .method("PATCH", HttpRequest.BodyPublishers.noBody())
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> sendDelete(String path) throws Exception {
        HttpRequest request = baseRequest(path, true).DELETE().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static JsonObject decodeJwtPayload(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length < 2) return null;
            String decoded = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            return JsonParser.parseString(decoded).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }

    private static String getStr(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString() : "";
    }

    private static String extractBuildingNumber(String buildingName) {
        String digits = buildingName.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? "미지정" : digits + "호관";
    }

    private static String extractReasonFromTitle(String title) {
        if (title.contains("노후화")) return "노후화";
        if (title.contains("파손")) return "파손";
        if (title.contains("초기불량")) return "초기불량";
        return "기타/미상";
    }

    private static String extractItemFromTitle(String title, String fallbackCategory) {
        if (title != null && title.startsWith("[")) {
            int slashIdx = title.indexOf("/");
            int closeIdx = title.indexOf("]");
            if (slashIdx > 1 && closeIdx > slashIdx) {
                return title.substring(1, slashIdx).trim();
            }
        }
        return toKoreanCategory(fallbackCategory);
    }

    private static String toEnumCategory(String item) {
        if (item.contains("모니터") || item.contains("마우스") || item.contains("키보드")
                || item.contains("책상") || item.contains("의자") || item.contains("프로젝터")) {
            return "EQUIPMENT";
        }
        if (item.contains("에어컨") || item.contains("난방") || item.contains("조명")
                || item.contains("시설") || item.contains("화장실")) {
            return "FACILITY";
        }
        return "OTHER";
    }

    private static String toKoreanCategory(String en) {
        switch (en) {
            case "EQUIPMENT": return "비품";
            case "FACILITY": return "시설";
            default: return "기타";
        }
    }

    private static String toEnumStatus(String kr) {
        switch (kr) {
            case "확인 중": return "CHECKING";
            case "처리 중": return "IN_PROGRESS";
            case "완료": return "COMPLETED";
            default: return "RECEIVED";
        }
    }

    private static String toKoreanStatus(String en) {
        switch (en) {
            case "CHECKING": return "확인 중";
            case "IN_PROGRESS": return "처리 중";
            case "COMPLETED": return "완료";
            default: return "접수됨";
        }
    }
}