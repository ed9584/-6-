# 🏫 교내 시설·비품 민원 관리 시스템

교내 강의실 및 공용 공간의 시설·비품 고장을 학생들이 간편하게 사진과 함께 제보하고, 관리자가 실시간으로 상태를 업데이트하며 답변을 등록할 수 있는 데스크톱 애플리케이션입니다.

---

## 🛠 기술 스택 (Tech Stack)

| 구분 | 사용 기술 |
| :--- | :--- |
| **Backend** | Java 17, Spring Boot, Spring Security (JWT), Spring Data JPA, Gradle |
| **Frontend** | Java 17, JavaFX, Maven, Gson |
| **Database** | MySQL 8.0+ (`dongeui_db`) |

---

## ✨ 주요 기능

* **회원 인증 및 권한 분리:** 학번 기반 회원가입 및 로그인, 학생(`STUDENT`) / 관리자(`ADMIN`) 화면 자동 분기
* **민원 등록 및 조회 (학생):** 건물/호실, 비품, 고장 원인, 해시태그, 사진 첨부(이미지 업로드)를 통한 민원 접수 및 실시간 목록 확인
* **상세보기 및 이미지 확대:** 민원 상세 내용과 첨부된 현장 사진 미리보기(클릭 시 원본 크기 확대) 지원
* **공감 및 삭제:** 민원 공감 기능(중복 공감 방지), 작성자 본인의 민원 삭제 기능
* **관리자 대시보드:** 전체 민원 처리 상태 변경(`접수됨` → `확인 중` → `처리 중` → `완료`), 관리자 답변 등록 및 DB 저장, 민원 일괄 삭제(연관 답변·공감 함께 정리)

---

## 📋 사전 요구사항 (Prerequisites)

프로젝트를 실행할 PC에 아래 프로그램이 설치되어 있어야 합니다.

1. **JDK 17** (환경 변수 `JAVA_HOME` 설정 권장)
2. **MySQL Server 8.0 이상** (및 MySQL Workbench)
3. **IDE:** VS Code 또는 IntelliJ IDEA

---

## 🚀 설치 및 실행 방법

### 1단계. MySQL 데이터베이스 생성

1. PC에서 **MySQL 서버(`MySQL80` 서비스)**가 실행 중인지 확인합니다.
2. MySQL Workbench 또는 터미널에서 아래 SQL을 실행하여 데이터베이스를 생성합니다.

```sql
CREATE DATABASE IF NOT EXISTS dongeui_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;
```

> **참고:** 테이블(`member`, `complaints`, `answers`, `sympathy`, `complaint_images` 등)은 백엔드 서버 최초 실행 시 JPA에 의해 자동으로 생성됩니다.

---

### 2단계. 백엔드(Spring Boot) 설정 및 실행

1. 백엔드 프로젝트 폴더의 `src/main/resources/application.properties` 파일을 엽니다.
2. 실행하는 PC의 MySQL 계정 정보에 맞게 `username`과 `password`를 수정합니다.

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/dongeui_db?serverTimezone=Asia/Seoul&characterEncoding=UTF-8
spring.datasource.username=root
spring.datasource.password=본인_MySQL_비밀번호
```

3. 백엔드 프로젝트 최상위 폴더에서 터미널을 열고 서버를 실행합니다. (또는 IDE에서 메인 Application 클래스 실행)

```bash
# Windows
./gradlew.bat bootRun

# macOS / Linux
./gradlew bootRun
```

* 서버가 정상적으로 실행되면 **`http://localhost:8080`** 포트에서 대기합니다.

---

### 3단계. 프론트엔드(JavaFX) 실행

1. 백엔드 서버가 켜진 상태에서 프론트엔드(`complaint-app`) 폴더로 이동합니다.
2. 터미널에서 아래 명령어를 실행하거나, IDE에서 `App.java`를 직접 실행합니다.

```bash
mvn javafx:run
```

---

## 🔑 관리자(`ADMIN`) 계정 설정 방법

기본 회원가입으로 생성된 계정은 모두 학생(`STUDENT`) 권한을 가집니다. 관리자 대시보드를 테스트하려면 아래 순서대로 권한을 변경해 주세요.

1. 실행된 JavaFX 앱의 **회원가입** 화면에서 아이디를 `admin`으로 가입합니다. (비밀번호는 자유 설정)
2. MySQL Workbench에서 아래 쿼리를 실행하여 관리자 권한을 부여합니다.

```sql
USE dongeui_db;
UPDATE member SET role = 'ADMIN' WHERE student_id = 'admin';
```

3. 앱에서 `admin` 계정으로 로그인하면 **관리자 대시보드** 화면으로 자동 이동합니다.

---

## 🧹 시연 전 데이터 초기화 (선택 사항)

테스트 민원을 지우고 1번부터 깔끔하게 시연하고 싶을 때 MySQL Workbench에서 아래 쿼리를 실행합니다. *(가입해 둔 회원 및 `admin` 계정은 유지됩니다.)*

```sql
USE dongeui_db;
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE answers;
TRUNCATE TABLE sympathy;
TRUNCATE TABLE complaint_images;
TRUNCATE TABLE complaint_tags;
TRUNCATE TABLE complaints;
SET FOREIGN_KEY_CHECKS = 1;
```

---

## ⚠️ 자주 발생하는 문제 해결 (Troubleshooting)

* **백엔드 실행 시 DB 연결 오류 (`Access denied` / `Communications link failure`)**
  * Windows 서비스에서 `MySQL80`이 실행 중인지 확인하고, `application.properties`의 MySQL 비밀번호가 현재 PC의 비밀번호와 일치하는지 확인하세요.
* **다른 PC에서 내 서버로 접속하고 싶은 경우 (같은 Wi-Fi 환경)**
  * 서버 PC의 Windows 방화벽에서 `8080` 포트를 허용합니다.
  * 클라이언트 PC의 `ApiClient.java`에서 `BASE_URL`의 `localhost`를 서버 PC의 내부 IP(예: `http://192.168.0.10:8080/api`)로 변경한 뒤 실행합니다.
* **첨부 이미지가 보이지 않는 경우**
  * 백엔드 프로젝트 루트 경로에 `uploads` 폴더 생성 권한이 있는지 확인하세요.