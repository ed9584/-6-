# Java 클래스 관계도

민원 관리 프로그램의 클래스 구조를 수업 발표용으로 정리한 문서입니다. 화살표는 상속·구현 또는 코드에서 확인되는 호출/참조 관계를 나타냅니다.

## 1. 프로그램 시작점과 전체 구조

```mermaid
flowchart LR
    subgraph JavaFX["JavaFX 프런트엔드"]
        App["App\n화면 및 사용자 이벤트"]
        ApiClient["ApiClient\nHTTP 요청 및 응답 처리"]
        App -->|"호출"| ApiClient
    end

    subgraph Backend["Spring Boot 백엔드"]
        Boot["SchoolComplaintBackendApplication\n백엔드 main()"]
        Context["Spring Boot ApplicationContext"]
        Controllers["Controller 계층\n요청 수신 및 응답 반환"]
        Services["Service 계층\n업무 규칙 처리"]
        Repositories["Repository 계층\nDB 접근"]
        Entities["Entity 클래스\nDB 테이블 매핑"]

        Boot -->|"SpringApplication.run()"| Context
        Context -. "component scan / DI" .-> Controllers
        Controllers --> Services
        Services --> Repositories
        Repositories --> Entities
    end

    ApiClient -->|"HTTP / JSON"| Controllers
    Repositories -->|"JPA / Hibernate"| Database[(MySQL)]
```

`SchoolComplaintBackendApplication`은 백엔드 실행을 시작하고, `App`은 JavaFX 화면을 시작합니다. 두 클래스는 서로 상속 관계가 아니라 각각 별도의 실행 시작점입니다.

## 2. 백엔드 클래스 의존 관계

```mermaid
flowchart TB
    subgraph Controllers["Controller"]
        UC["UserController"]
        CC["ComplaintController"]
        AC["AdminComplaintController"]
        AnsC["AnswerController"]
        TagC["TagController"]
        SymC["SympathyController"]
        ImgC["ComplaintImageController"]
    end

    subgraph Services["Service"]
        US["UserService"]
        CS["ComplaintService"]
        AnsS["AnswerService"]
        TagS["TagService"]
        SymS["SympathyService"]
        FSS["FileStorageService"]
        UDS["CustomUserDetailsService"]
    end

    AuthManager["AuthenticationManager"]

    subgraph Repositories["Repository"]
        MR["MemberRepository"]
        CR["ComplaintRepository"]
        AR["AnswerRepository"]
        TR["TagRepository"]
        CTR["ComplaintTagRepository"]
        SR["SympathyRepository"]
        CIR["ComplaintImageRepository"]
    end

    UC --> US
    CC --> CS
    AC --> CS
    AnsC --> AnsS
    TagC --> TagS
    SymC --> SymS
    ImgC --> CIR

    US --> MR
    US --> AuthManager
    AuthManager --> UDS
    CS --> CR
    CS --> MR
    CS --> CIR
    CS --> FSS
    CS --> SR
    CS --> AR
    AnsS --> AR
    TagS --> TR
    TagS --> CR
    TagS --> CTR
    SymS --> SR
    SymS --> CR
    SymS --> MR
    UDS --> MR
```

## 3. 상속 및 인터페이스 구현 관계

```mermaid
classDiagram
    class JavaFXApplication
    class App
    JavaFXApplication <|-- App : extends

    class JpaRepository {
        <<interface>>
    }
    class MemberRepository
    class ComplaintRepository
    class AnswerRepository
    class TagRepository
    class ComplaintTagRepository
    class SympathyRepository
    class ComplaintImageRepository

    JpaRepository <|-- MemberRepository : extends
    JpaRepository <|-- ComplaintRepository : extends
    JpaRepository <|-- AnswerRepository : extends
    JpaRepository <|-- TagRepository : extends
    JpaRepository <|-- ComplaintTagRepository : extends
    JpaRepository <|-- SympathyRepository : extends
    JpaRepository <|-- ComplaintImageRepository : extends

    class UserDetailsService {
        <<interface>>
    }
    class CustomUserDetailsService
    UserDetailsService <|.. CustomUserDetailsService : implements

    class AuthenticationEntryPoint {
        <<interface>>
    }
    class RestAuthenticationEntryPoint
    AuthenticationEntryPoint <|.. RestAuthenticationEntryPoint : implements

    class AccessDeniedHandler {
        <<interface>>
    }
    class RestAccessDeniedHandler
    AccessDeniedHandler <|.. RestAccessDeniedHandler : implements
```

이 프로젝트의 도메인 클래스(`Member`, `Complaint` 등) 사이에는 별도의 상속 계층이 없습니다. `Role`, `ComplaintStatus`, `ComplaintCategory`는 상속 클래스가 아니라 열거형(enum)입니다.

## 4. Entity와 DB 관계

```mermaid
classDiagram
    class Member {
        Integer memberId
        String studentId
        String password
        String name
        Role role
    }
    class Complaint {
        Long id
        String title
        String content
        ComplaintCategory category
        ComplaintStatus status
    }
    class ComplaintImage
    class ComplaintTag
    class Tag
    class Sympathy
    class Answer {
        Long complaintId
        String adminStudentId
        String content
    }
    class Role {
        <<enumeration>>
        STUDENT
        ADMIN
    }
    class ComplaintCategory {
        <<enumeration>>
    }
    class ComplaintStatus {
        <<enumeration>>
    }

    Member "1" <-- "0..*" Complaint : 작성자
    Complaint "1" *-- "0..*" ComplaintImage : images
    Complaint "1" *-- "0..*" ComplaintTag : tags
    Tag "1" <-- "0..*" ComplaintTag : tag
    Complaint "1" <-- "0..*" Sympathy : 공감 대상
    Member "1" <-- "0..*" Sympathy : 공감 회원

    Member --> Role : role
    Complaint --> ComplaintCategory : category
    Complaint --> ComplaintStatus : status
    Answer ..> Complaint : complaintId로 논리 참조
```

- `Complaint`와 `Tag`는 `ComplaintTag`를 연결 엔티티로 사용하는 다대다 구조입니다.
- `ComplaintImage`와 `ComplaintTag`는 민원에 종속되어 있고, `Complaint`에서 cascade 및 orphan removal을 설정합니다.
- `Answer`에는 `Complaint` 객체나 JPA `@ManyToOne` 필드가 없습니다. 현재는 `complaintId` 숫자 값으로만 민원을 식별하므로 점선은 논리적 참조를 뜻합니다.
- 한 회원이 여러 민원을 작성하고 공감할 수 있습니다. 같은 회원이 같은 민원에 중복 공감하지 않도록 `Sympathy`에 복합 유일 제약이 있습니다.

## 5. 요청·응답 DTO 관계

```mermaid
classDiagram
    class UserController
    class ComplaintController
    class ComplaintResponse
    class ComplaintImageResponse
    class SignupRequest
    class LoginRequest
    class LoginResponse
    class ComplaintCreateRequest
    class ComplaintUpdateRequest
    class TagController
    class TagRequest

    UserController ..> SignupRequest : 회원가입 요청
    UserController ..> LoginRequest : 로그인 요청
    UserController ..> LoginResponse : 로그인 응답

    ComplaintController ..> ComplaintCreateRequest : 민원 등록 요청
    ComplaintController ..> ComplaintUpdateRequest : 민원 수정 요청
    ComplaintController ..> ComplaintResponse : 민원 조회 응답
    ComplaintResponse o-- ComplaintImageResponse : images 목록 포함

    TagController ..> TagRequest : 태그 등록 요청
```

답변 API는 현재 응답 DTO 대신 `Answer` Entity를 직접 반환합니다.

## 6. 보안 클래스 관계

```mermaid
flowchart LR
    SecurityConfig["SecurityConfig\nSpring Security 및 Bean 구성"]
    UserService["UserService"]
    AuthManager["AuthenticationManager"]
    UserDetails["CustomUserDetailsService"]
    MemberRepository["MemberRepository"]
    JwtService["JwtService"]
    KeyProvider["JwtSecretKeyProvider"]
    AuthEntry["RestAuthenticationEntryPoint"]
    DeniedHandler["RestAccessDeniedHandler"]
    PasswordEncoder["PasswordEncoder"]
    JwtEncoder["JwtEncoder"]
    JwtDecoder["JwtDecoder"]

    SecurityConfig --> UserDetails
    SecurityConfig --> PasswordEncoder
    SecurityConfig --> KeyProvider
    SecurityConfig --> AuthEntry
    SecurityConfig --> DeniedHandler
    SecurityConfig --> JwtEncoder
    SecurityConfig --> JwtDecoder
    SecurityConfig --> AuthManager
    UserService --> MemberRepository
    UserService --> PasswordEncoder
    UserService --> JwtService
    UserService --> AuthManager
    AuthManager --> UserDetails
    UserDetails --> MemberRepository
    JwtService --> JwtEncoder
    KeyProvider --> JwtEncoder
    KeyProvider --> JwtDecoder
```

## 핵심 발표 설명

1. 프런트엔드 `App`이 화면 입력을 받고 `ApiClient`를 통해 백엔드 API를 호출합니다.
2. Controller는 HTTP 요청을 받고 Service에 업무 처리를 맡깁니다.
3. Service는 Repository를 이용해 Entity 데이터를 읽고 저장합니다.
4. Repository들은 Spring Data JPA의 `JpaRepository`를 확장해 기본 DB 작업을 제공합니다.
5. Entity의 필드와 연관관계가 MySQL 테이블 및 외래 키 관계에 대응합니다.
6. 사용자 정의 상속은 `App extends Application`이며, 나머지 주요 관계는 인터페이스 구현, 계층 간 의존, Entity 연관관계입니다.
