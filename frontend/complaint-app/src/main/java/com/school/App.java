package com.school;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.prefs.Preferences;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

public class App extends Application {

    private static final String ALL_TAGS = "전체 태그";
    private static final PseudoClass READ_ROW = PseudoClass.getPseudoClass("read");

    private Stage window;
    private Scene loginScene;
    private Scene signUpScene;
    private Scene studentScene;
    private Scene adminScene;

    private ObservableList<ComplaintData> dbList = FXCollections.observableArrayList();
    private final Set<String> readComplaintIds = new HashSet<>();
    private final Set<String> knownComplaintIds = new HashSet<>();
    private final List<TableView<ComplaintData>> complaintTables = new ArrayList<>();
    private final List<Button> themeButtons = new ArrayList<>();
    private final List<Button> fullScreenButtons = new ArrayList<>();
    private final Preferences preferences = Preferences.userNodeForPackage(App.class);
    private boolean darkMode;
    private boolean adminRefreshInProgress;
    private Timeline adminRefreshTimeline;
    private Label urgentBanner;
    private ComboBox<String> adminTagFilter;
    private FilteredList<ComplaintData> adminFilteredComplaints;

    private ApiClient.MemberDto currentUser = null; // 현재 로그인된 사용자
    private File selectedPhotoFile = null; // 첨부한 실제 사진 파일 보관

    @Override
    public void start(Stage primaryStage) {
        this.window = primaryStage;
        this.darkMode = preferences.getBoolean("darkMode", false);
        window.fullScreenProperty().addListener((observable, oldValue, newValue) -> updateFullScreenButtons());
        window.setFullScreenExitHint("ESC 키를 눌러 전체 화면을 종료할 수 있습니다.");

        // ==========================================
        // 1. 로그인 화면 구성
        // ==========================================
        VBox loginLayout = new VBox(20);
        loginLayout.setAlignment(Pos.TOP_CENTER);
        loginLayout.setPadding(new Insets(120, 0, 0, 0));
        loginLayout.getStyleClass().add("bg-pane");

        ImageView logoView = new ImageView();
        try {
            logoView.setImage(new Image(getClass().getResourceAsStream("/logo.png")));
            logoView.setFitWidth(120);
            logoView.setPreserveRatio(true);
        } catch (Exception e) {}

        Label loginTitle = new Label("동의대학교 민원 시스템");
        loginTitle.getStyleClass().add("title-label");

        VBox loginCard = new VBox(15);
        loginCard.setAlignment(Pos.CENTER);
        loginCard.setPadding(new Insets(35));
        loginCard.getStyleClass().add("card");
        loginCard.setMaxWidth(360);

        TextField idField = new TextField();
        idField.setPromptText("학번 또는 사번 (admin 입력 시 관리자)");
        PasswordField pwField = new PasswordField();
        pwField.setPromptText("비밀번호");

        Button loginBtn = new Button("로그인");
        loginBtn.getStyleClass().add("primary-btn");
        loginBtn.setMaxWidth(Double.MAX_VALUE);

        Button goToSignUpBtn = new Button("회원가입");
        goToSignUpBtn.getStyleClass().add("secondary-btn");
        goToSignUpBtn.setMaxWidth(Double.MAX_VALUE);

        loginCard.getChildren().addAll(idField, pwField, loginBtn, goToSignUpBtn);
        loginLayout.getChildren().addAll(logoView, loginTitle, loginCard);

        loginScene = new Scene(loginLayout, 900, 700);
        loadCSS(loginScene);

        // ==========================================
        // 2. 회원가입 화면 구성
        // ==========================================
        VBox signUpLayout = new VBox(20);
        signUpLayout.setAlignment(Pos.CENTER);
        signUpLayout.getStyleClass().add("bg-pane");
        Label signUpTitle = new Label("회원가입");
        signUpTitle.getStyleClass().add("title-label");

        VBox signUpCard = new VBox(15);
        signUpCard.setPadding(new Insets(35));
        signUpCard.getStyleClass().add("card");
        signUpCard.setMaxWidth(360);

        TextField newNameField = new TextField(); newNameField.setPromptText("이름");
        TextField newIdField = new TextField(); newIdField.setPromptText("학번 또는 사번");
        PasswordField newPwField = new PasswordField(); newPwField.setPromptText("비밀번호");
        Button submitSignUpBtn = new Button("가입완료"); submitSignUpBtn.getStyleClass().add("primary-btn");
        Button cancelSignUpBtn = new Button("취소"); cancelSignUpBtn.getStyleClass().add("secondary-btn");

        submitSignUpBtn.setMaxWidth(Double.MAX_VALUE); cancelSignUpBtn.setMaxWidth(Double.MAX_VALUE);
        signUpCard.getChildren().addAll(newNameField, newIdField, newPwField, submitSignUpBtn, cancelSignUpBtn);
        signUpLayout.getChildren().addAll(signUpTitle, signUpCard);
        signUpScene = new Scene(signUpLayout, 900, 700);
        loadCSS(signUpScene);

        // ==========================================
        // 3. 학생용 메인 화면 (탭: 민원 신청 / 민원 목록)
        // ==========================================
        TabPane studentTabPane = new TabPane();

        // --- 탭 1: 민원 신청 폼 ---
        Tab formTab = new Tab("민원 신청");
        formTab.setClosable(false);
        VBox formLayout = new VBox(15);
        formLayout.setPadding(new Insets(30));
        formLayout.getStyleClass().add("bg-pane");

        VBox formCard = new VBox(15);
        formCard.setPadding(new Insets(20));
        formCard.getStyleClass().add("card");

        GridPane formGrid = new GridPane();
        formGrid.setHgap(15); formGrid.setVgap(15);
        for (double width : new double[] {18, 32, 18, 32}) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(width);
            column.setHgrow(Priority.ALWAYS);
            formGrid.getColumnConstraints().add(column);
        }
        for (int row = 0; row < 5; row++) {
            RowConstraints constraints = new RowConstraints();
            if (row == 4) constraints.setVgrow(Priority.ALWAYS);
            formGrid.getRowConstraints().add(constraints);
        }

        ComboBox<String> buildingBox = new ComboBox<>();
        buildingBox.getItems().addAll(
            "1 대학본관", "2 법정관", "3 상경관", "5 국제관", "6 동의스포츠센터",
            "7 상영관(제2학생회관)", "8 수덕전(학생회관)", "9 제1인문관", "10 제2인문관", "11 효민체육관",
            "12 중앙도서관", "13 성파글로벌관", "14 제2효민생활관", "15 의료보건관", "16 생활과학관",
            "17 음악관", "18 창의관", "19 지천관", "20 산학협력관", "21 건윤관",
            "22 공학관", "23 정보공학관", "24 제1효민생활관", "25 학생군사교육단", "26 행복기숙사(미래생활관)"
        );
        buildingBox.setValue("23 정보공학관"); buildingBox.setMaxWidth(Double.MAX_VALUE);
        TextField roomField = new TextField(); roomField.setPromptText("호실 입력 (예: 501호)");

        ComboBox<String> itemBox = new ComboBox<>();
        itemBox.getItems().addAll("모니터", "마우스", "키보드", "책상", "의자", "빔프로젝터", "에어컨", "기타");
        itemBox.setValue("모니터");

        ComboBox<String> reasonBox = new ComboBox<>();
        reasonBox.getItems().addAll("노후화", "파손", "초기불량", "기타/미상");
        reasonBox.setValue("노후화");

        TextField tagField = new TextField(); tagField.setPromptText("예: #파손 #긴급 #수업지연");

        Button photoBtn = new Button("사진 첨부");
        Label photoLabel = new Label("첨부된 파일 없음");
        photoLabel.setStyle("-fx-text-fill: gray;");
        HBox photoBox = new HBox(10, photoBtn, photoLabel);
        photoBox.setAlignment(Pos.CENTER_LEFT);

        photoBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("이미지 파일", "*.png", "*.jpg", "*.jpeg"));
            File file = fc.showOpenDialog(window);
            if (file != null) {
                selectedPhotoFile = file;
                photoLabel.setText(file.getName());
            }
        });

        TextArea contentArea = new TextArea();
        contentArea.setPromptText("상세 내용을 작성해주세요.");
        contentArea.setPrefRowCount(4); contentArea.setWrapText(true);

        formGrid.add(new Label("장소(건물)"), 0, 0); formGrid.add(buildingBox, 1, 0);
        formGrid.add(new Label("호실/세부장소"), 2, 0); formGrid.add(roomField, 3, 0);
        formGrid.add(new Label("비품 항목"), 0, 1); formGrid.add(itemBox, 1, 1);
        formGrid.add(new Label("고장 원인"), 2, 1); formGrid.add(reasonBox, 3, 1);
        formGrid.add(new Label("해시태그"), 0, 2); formGrid.add(tagField, 1, 2, 3, 1);
        formGrid.add(new Label("현장 사진"), 0, 3); formGrid.add(photoBox, 1, 3, 3, 1);
        formGrid.add(new Label("상세 내용"), 0, 4); formGrid.add(contentArea, 1, 4, 3, 1);

        formCard.getChildren().add(formGrid);
        VBox.setVgrow(formGrid, Priority.ALWAYS);
        VBox.setVgrow(formCard, Priority.ALWAYS);
        GridPane.setVgrow(contentArea, Priority.ALWAYS);
        Button submitBtn = new Button("민원 제출하기"); submitBtn.getStyleClass().add("primary-btn");
        Button stdLogoutBtn = new Button("로그아웃"); stdLogoutBtn.getStyleClass().add("secondary-btn");
        HBox stdBtnBox = new HBox(15, submitBtn, stdLogoutBtn);
        stdBtnBox.setAlignment(Pos.CENTER);

        formLayout.getChildren().addAll(new Label("시설 및 비품 민원 접수"), formCard, stdBtnBox);
        formTab.setContent(formLayout);

        // --- 탭 2: 민원 목록 및 공감(고쳐줘요) ---
        Tab listTab = new Tab("민원 목록");
        listTab.setClosable(false);
        VBox listLayout = new VBox(15);
        listLayout.setPadding(new Insets(30));
        listLayout.getStyleClass().add("bg-pane");

        TableView<ComplaintData> studentTable = createTableView();
        studentTable.setItems(dbList);
        VBox.setVgrow(studentTable, Priority.ALWAYS);

        Button viewStdDetailBtn = new Button("상세보기");
        viewStdDetailBtn.getStyleClass().add("secondary-btn");
        viewStdDetailBtn.setOnAction(e -> {
            ComplaintData selected = studentTable.getSelectionModel().getSelectedItem();
            if (selected != null) openComplaintDetails(selected);
            else showAlert(Alert.AlertType.WARNING, "상세 내용을 볼 민원을 표에서 선택해주세요.");
        });

        Button sympathyBtn = new Button("👍 이 민원 공감하기 (고쳐줘요!)");
        sympathyBtn.getStyleClass().add("primary-btn");

        Button refreshStdBtn = createIconButton("↻", "새로고침");
        refreshStdBtn.setOnAction(e -> loadComplaintsFromServer());

        sympathyBtn.setOnAction(e -> {
            ComplaintData selected = studentTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert(Alert.AlertType.WARNING, "공감할 민원을 표에서 먼저 선택해주세요.");
                return;
            }
            if (currentUser == null) return;

            try {
                int compId = Integer.parseInt(selected.getId());
                String errorMsg = ApiClient.postSympathy(compId, currentUser.memberId.intValue());
                if (errorMsg == null) {
                    int currentLikes = Integer.parseInt(selected.getLikes());
                    selected.setLikes(String.valueOf(currentLikes + 1));
                    selected.setSympathized(true);
                    showAlert(Alert.AlertType.INFORMATION, "해당 민원에 공감하셨습니다!");
                } else {
                    showAlert(Alert.AlertType.WARNING, errorMsg);
                }
            } catch (Exception ex) {
                showAlert(Alert.AlertType.ERROR, "서버 통신 오류: " + ex.getMessage());
            }
        });

        Button deleteStdBtn = new Button("내 민원 삭제");
        deleteStdBtn.getStyleClass().add("secondary-btn");
        deleteStdBtn.setOnAction(e -> {
            ComplaintData selected = studentTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert(Alert.AlertType.WARNING, "삭제할 민원을 표에서 선택해주세요.");
                return;
            }
            Alert confirm = createAlert(Alert.AlertType.CONFIRMATION, "선택한 민원을 정말 삭제하시겠습니까?");
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

            try {
                int compId = Integer.parseInt(selected.getId());
                if (ApiClient.deleteMyComplaint(compId)) {
                    showAlert(Alert.AlertType.INFORMATION, "민원이 삭제되었습니다.");
                    loadComplaintsFromServer();
                } else {
                    showAlert(Alert.AlertType.WARNING, "본인이 작성한 민원만 삭제할 수 있습니다.");
                }
            } catch (Exception ex) {
                showAlert(Alert.AlertType.ERROR, "서버 통신 오류: " + ex.getMessage());
            }
        });

        FlowPane stdActionBox = new FlowPane(10, 10, viewStdDetailBtn, sympathyBtn, deleteStdBtn);

        listLayout.getChildren().addAll(new Label("실시간 교내 민원 현황"), studentTable, stdActionBox);
        listTab.setContent(listLayout);
        studentTabPane.getTabs().addAll(formTab, listTab);
        HBox studentToolbar = createWindowToolbar();
        studentToolbar.getChildren().add(0, refreshStdBtn);
        VBox studentRoot = new VBox(10, studentToolbar, studentTabPane);
        studentRoot.getStyleClass().add("bg-pane");
        VBox.setVgrow(studentTabPane, Priority.ALWAYS);

        // 민원 목록 탭을 누를 때마다 DB 최신화
        listTab.setOnSelectionChanged(e -> {
            if (listTab.isSelected()) loadComplaintsFromServer();
        });

        studentScene = new Scene(studentRoot, 900, 700);
        loadCSS(studentScene);

        // ==========================================
        // 4. 관리자용 메인 화면 (대시보드)
        // ==========================================
        VBox adminLayout = new VBox(15);
        adminLayout.setPadding(new Insets(30));
        adminLayout.getStyleClass().add("bg-pane");

        Label adminTitle = new Label("관리자 대시보드 (민원 처리)");
        adminTitle.getStyleClass().add("title-label");
        ImageView adminLogo = new ImageView(logoView.getImage());
        adminLogo.setFitWidth(24);
        adminLogo.setFitHeight(24);
        adminLogo.setPreserveRatio(true);
        HBox adminTitleBox = new HBox(8, adminLogo, adminTitle);
        adminTitleBox.setAlignment(Pos.CENTER_LEFT);

        TableView<ComplaintData> adminTable = createTableView();
        adminFilteredComplaints = new FilteredList<>(dbList, complaint -> true);
        adminTable.setItems(adminFilteredComplaints);
        VBox.setVgrow(adminTable, Priority.ALWAYS);

        adminTagFilter = new ComboBox<>();
        adminTagFilter.setValue(ALL_TAGS);
        adminTagFilter.setPromptText("태그별 목록");
        adminTagFilter.setOnAction(event -> applyAdminTagFilter());
        dbList.addListener((ListChangeListener<ComplaintData>) change -> updateAdminTagOptions());

        Button adminRefreshBtn = createIconButton("↻", "새로고침");
        adminRefreshBtn.setOnAction(event -> refreshAdminComplaints());

        HBox adminToolbar = createWindowToolbar();
        adminToolbar.getChildren().add(0, adminRefreshBtn);
        HBox adminHeader = new HBox(12, adminTitleBox, new Region(), adminToolbar);
        HBox.setHgrow(adminHeader.getChildren().get(1), Priority.ALWAYS);

        urgentBanner = new Label();
        urgentBanner.getStyleClass().add("notification-banner");
        urgentBanner.setVisible(false);
        urgentBanner.setManaged(false);

        FlowPane controlBox = new FlowPane(10, 10);
        controlBox.setAlignment(Pos.CENTER_LEFT);
        controlBox.getStyleClass().add("card");
        controlBox.setPadding(new Insets(15));

        ComboBox<String> statusBox = new ComboBox<>();
        statusBox.getItems().addAll("접수됨", "확인 중", "처리 중", "완료");
        statusBox.setValue("처리 중");

        TextField answerInputField = new TextField();
        answerInputField.setPromptText("답변 등록 (DB 저장)");
        answerInputField.setPrefWidth(165);

        Button updateBtn = new Button("저장/업데이트");
        updateBtn.getStyleClass().add("primary-btn");

        Button viewAdmDetailBtn = new Button("상세보기");
        viewAdmDetailBtn.getStyleClass().add("secondary-btn");
        viewAdmDetailBtn.setOnAction(e -> {
            ComplaintData selected = adminTable.getSelectionModel().getSelectedItem();
            if (selected != null) openComplaintDetails(selected);
            else showAlert(Alert.AlertType.WARNING, "상세 내용을 볼 민원을 표에서 선택해주세요.");
        });

        Button deleteAdmBtn = new Button("삭제");
        deleteAdmBtn.getStyleClass().add("secondary-btn");
        deleteAdmBtn.setOnAction(e -> {
            ComplaintData selected = adminTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert(Alert.AlertType.WARNING, "삭제할 민원을 표에서 선택해주세요.");
                return;
            }
            Alert confirm = createAlert(
                    Alert.AlertType.CONFIRMATION,
                    "선택한 민원(#" + selected.getId() + ")을 삭제하시겠습니까?"
            );
            if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

            try {
                int compId = Integer.parseInt(selected.getId());
                if (ApiClient.deleteComplaint(compId)) {
                    showAlert(Alert.AlertType.INFORMATION, "민원이 DB에서 삭제되었습니다.");
                    loadComplaintsFromServer();
                } else {
                    showAlert(Alert.AlertType.ERROR, "민원 삭제에 실패했습니다.");
                }
            } catch (Exception ex) {
                showAlert(Alert.AlertType.ERROR, "서버 통신 오류: " + ex.getMessage());
            }
        });

        Button admLogoutBtn = new Button("로그아웃");
        admLogoutBtn.getStyleClass().add("secondary-btn");

        controlBox.getChildren().addAll(
                new Label("상태:"), statusBox, answerInputField,
                updateBtn, viewAdmDetailBtn, deleteAdmBtn, admLogoutBtn
        );
        adminLayout.getChildren().addAll(adminHeader, urgentBanner, adminTagFilter, adminTable, controlBox);

        adminScene = new Scene(adminLayout, 900, 700);
        loadCSS(adminScene);

        // ==========================================
        // 5. 화면 전환 및 DB 연동 로직 제어
        // ==========================================

        // 화면별 입력창 초기화 헬퍼
        Runnable resetLoginFields = () -> {
            idField.clear();
            pwField.clear();
        };

        Runnable resetSignUpFields = () -> {
            newNameField.clear();
            newIdField.clear();
            newPwField.clear();
        };

        Runnable resetStudentFields = () -> {
            buildingBox.setValue("23 정보공학관");
            roomField.clear();
            itemBox.setValue("모니터");
            reasonBox.setValue("노후화");
            tagField.clear();
            selectedPhotoFile = null;
            photoLabel.setText("첨부된 파일 없음");
            contentArea.clear();
            studentTable.getSelectionModel().clearSelection();
            studentTabPane.getSelectionModel().select(formTab);
        };

        Runnable resetAdminFields = () -> {
            statusBox.setValue("처리 중");
            answerInputField.clear();
            adminTable.getSelectionModel().clearSelection();
        };

        loginBtn.setOnAction(e -> {
            String id = idField.getText().trim();
            String pw = pwField.getText().trim();
            if (id.isEmpty() || pw.isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "아이디와 비밀번호를 입력해주세요.");
                return;
            }
            try {
                ApiClient.MemberDto user = ApiClient.login(id, pw);
                if (user != null) {
                    currentUser = user;
                    loadReadState(user.studentId);
                    resetLoginFields.run();
                    loadComplaintsFromServer();
                    if ("ADMIN".equalsIgnoreCase(user.role) || "admin".equalsIgnoreCase(user.studentId)) {
                        resetAdminFields.run();
                        initializeKnownComplaintIds();
                        startAdminPolling();
                        window.setScene(adminScene);
                    } else {
                        stopAdminPolling();
                        resetStudentFields.run();
                        window.setScene(studentScene);
                    }
                }
                else {
                    showAlert(Alert.AlertType.ERROR, "아이디 또는 비밀번호가 올바르지 않습니다.");
                }
            } catch (Exception ex) {
                showAlert(Alert.AlertType.ERROR, "서버에 연결할 수 없습니다.\n스프링 부트 서버가 실행 중인지 확인해주세요.");
            }
        });

        submitSignUpBtn.setOnAction(e -> {
            String name = newNameField.getText().trim();
            String id = newIdField.getText().trim();
            String pw = newPwField.getText().trim();
            if (name.isEmpty() || id.isEmpty() || pw.isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "모든 항목을 입력해주세요.");
                return;
            }
            try {
                boolean ok = ApiClient.registerMember(id, pw, name);
                if (ok) {
                    showAlert(Alert.AlertType.INFORMATION, "회원가입이 완료되었습니다!");
                    newNameField.clear(); newIdField.clear(); newPwField.clear();
                    window.setScene(loginScene);
                } else {
                    showAlert(Alert.AlertType.WARNING, "이미 존재하는 학번이거나 가입에 실패했습니다.");
                }
            } catch (Exception ex) {
                showAlert(Alert.AlertType.ERROR, "서버 연결 오류: " + ex.getMessage());
            }
        });

        submitBtn.setOnAction(e -> {
            if (roomField.getText().trim().isEmpty() || contentArea.getText().trim().isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "호실과 상세 내용을 모두 입력해주세요.");
                return;
            }
            try {
                Long memberId = currentUser != null ? currentUser.memberId : null;
                String photoPath = (selectedPhotoFile != null) ? selectedPhotoFile.getAbsolutePath() : "";
                boolean ok = ApiClient.submitComplaint(
                        memberId, buildingBox.getValue(), roomField.getText().trim(),
                        itemBox.getValue(), reasonBox.getValue(),
                        tagField.getText().trim(), photoPath, contentArea.getText().trim()
                );
                if (ok) {
                    showAlert(Alert.AlertType.INFORMATION, "민원이 DB에 성공적으로 접수되었습니다.");
                    roomField.clear(); tagField.clear(); contentArea.clear();
                    selectedPhotoFile = null;
                    photoLabel.setText("첨부된 파일 없음");
                    loadComplaintsFromServer();
                    studentTabPane.getSelectionModel().select(listTab);
                } else {
                    showAlert(Alert.AlertType.ERROR, "민원 접수에 실패했습니다.");
                }
            } catch (Exception ex) {
                showAlert(Alert.AlertType.ERROR, "서버 통신 오류: " + ex.getMessage());
            }
        });

        updateBtn.setOnAction(e -> {
            ComplaintData selected = adminTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert(Alert.AlertType.WARNING, "업데이트할 민원을 선택해주세요.");
                return;
            }

            try {
                int compId = Integer.parseInt(selected.getId());
                String newStatus = statusBox.getValue();
                String answerText = answerInputField.getText().trim();

                // 1) 민원 상태 DB 업데이트 (PATCH /api/admin/complaints/{id}/status)
                boolean statusOk = ApiClient.updateComplaintStatus(compId, newStatus);
                if (!statusOk) {
                    showAlert(Alert.AlertType.ERROR, "상태 변경에 실패했습니다.\n(관리자 권한 계정으로 로그인되어 있는지 확인해주세요.)");
                    return;
                }
                selected.setStatus(newStatus);

                // 2) 답변 입력란에 내용이 있으면 DB에 함께 저장 (POST /api/answers)
                if (!answerText.isEmpty()) {
                    int adminId = currentUser != null ? currentUser.memberId.intValue() : 1;
                    boolean answerOk = ApiClient.postAnswer(compId, adminId, answerText);
                    if (answerOk) {
                        selected.setAnswer(answerText);
                        answerInputField.clear();
                        showAlert(Alert.AlertType.INFORMATION, "민원 상태와 관리자 답변이 DB에 저장되었습니다.");
                    } else {
                        showAlert(Alert.AlertType.WARNING, "상태는 DB에 변경되었으나 답변 저장에 실패했습니다.");
                    }
                } else {
                    showAlert(Alert.AlertType.INFORMATION, "민원 상태가 DB에 저장되었습니다.");
                }
            } catch (Exception ex) {
                showAlert(Alert.AlertType.ERROR, "서버 통신 오류: " + ex.getMessage());
            }
        });

        goToSignUpBtn.setOnAction(e -> {
            resetLoginFields.run();
            resetSignUpFields.run();
            window.setScene(signUpScene);
        });

        cancelSignUpBtn.setOnAction(e -> {
            resetSignUpFields.run();
            resetLoginFields.run();
            window.setScene(loginScene);
        });

        stdLogoutBtn.setOnAction(e -> {
            stopAdminPolling();
            ApiClient.logout();
            currentUser = null;
            readComplaintIds.clear();
            resetStudentFields.run();
            resetLoginFields.run();
            window.setScene(loginScene);
        });

        admLogoutBtn.setOnAction(e -> {
            stopAdminPolling();
            ApiClient.logout();
            currentUser = null;
            readComplaintIds.clear();
            resetAdminFields.run();
            resetLoginFields.run();
            window.setScene(loginScene);
        });

        window.setTitle("동의대학교 민원 앱");
        window.setResizable(true);
        window.setMinWidth(760);
        window.setMinHeight(560);
        window.setScene(loginScene);
        applyThemeToScenes();
        window.show();
    }

    // DB에서 최신 민원 목록 불러오기
    private void loadComplaintsFromServer() {
        try {
            List<ComplaintData> fetched = ApiClient.fetchAllComplaints();
            dbList.setAll(fetched);
        } catch (Exception ex) {
            showAlert(Alert.AlertType.ERROR, "목록을 불러오지 못했습니다: " + ex.getMessage());
        }
    }

    private HBox createWindowToolbar() {
        Button themeButton = createIconButton("", darkMode ? "화이트 모드" : "다크 모드");
        themeButton.getStyleClass().add("theme-toggle-btn");
        themeButton.setOnAction(event -> {
            darkMode = !darkMode;
            preferences.putBoolean("darkMode", darkMode);
            applyThemeToScenes();
        });
        themeButtons.add(themeButton);

        Button fullScreenButton = createIconButton("⛶", "전체 화면");
        fullScreenButton.setOnAction(event -> window.setFullScreen(!window.isFullScreen()));
        fullScreenButtons.add(fullScreenButton);

        HBox toolbar = new HBox(8, themeButton, fullScreenButton);
        toolbar.getStyleClass().add("toolbar");
        toolbar.setPadding(new Insets(8, 22, 8, 12));
        toolbar.setAlignment(Pos.CENTER_RIGHT);
        updateThemeButtons();
        updateFullScreenButtons();
        return toolbar;
    }

    private Button createIconButton(String icon, String tooltip) {
        Button button = new Button(icon);
        button.getStyleClass().addAll("secondary-btn", "round-icon-btn");
        button.setMinSize(42, 42);
        button.setPrefSize(42, 42);
        button.setMaxSize(42, 42);
        button.setTooltip(new Tooltip(tooltip));
        button.setAccessibleText(tooltip);
        return button;
    }

    private void updateThemeButtons() {
        for (Button button : themeButtons) {
            button.setText(darkMode ? "☀" : "☾");
            String nextMode = darkMode ? "화이트 모드" : "다크 모드";
            button.setTooltip(new Tooltip(nextMode));
            button.setAccessibleText(nextMode);
        }
    }

    private void updateFullScreenButtons() {
        for (Button button : fullScreenButtons) {
            String nextAction = window.isFullScreen() ? "전체 화면 종료" : "전체 화면";
            button.setText("⛶");
            button.setTooltip(new Tooltip(nextAction));
            button.setAccessibleText(nextAction);
        }
    }

    private void applyThemeToScenes() {
        for (Scene scene : Arrays.asList(loginScene, signUpScene, studentScene, adminScene)) {
            if (scene == null) continue;
            scene.getRoot().getStyleClass().remove("dark-mode");
            if (darkMode) scene.getRoot().getStyleClass().add("dark-mode");
        }
        updateThemeButtons();
    }

    private void applyAdminTagFilter() {
        if (adminFilteredComplaints == null || adminTagFilter == null) return;
        String selectedTag = adminTagFilter.getValue();
        adminFilteredComplaints.setPredicate(complaint ->
                selectedTag == null || ALL_TAGS.equals(selectedTag)
                        || getComplaintTags(complaint).contains(selectedTag));
    }

    private void updateAdminTagOptions() {
        if (adminTagFilter == null) return;
        String selectedTag = adminTagFilter.getValue();
        SortedSet<String> tags = new TreeSet<>();
        for (ComplaintData complaint : dbList) {
            tags.addAll(getComplaintTags(complaint));
        }

        adminTagFilter.getItems().setAll(ALL_TAGS);
        adminTagFilter.getItems().addAll(tags);
        adminTagFilter.setValue(tags.contains(selectedTag) ? selectedTag : ALL_TAGS);
        applyAdminTagFilter();
    }

    private Set<String> getComplaintTags(ComplaintData complaint) {
        Set<String> tags = new LinkedHashSet<>();
        for (String value : complaint.getTag().split("\\s+")) {
            String tag = value.trim();
            if (!tag.isEmpty()) {
                tags.add(tag.startsWith("#") ? tag : "#" + tag);
            }
        }
        return tags;
    }

    private void initializeKnownComplaintIds() {
        knownComplaintIds.clear();
        for (ComplaintData complaint : dbList) {
            knownComplaintIds.add(complaint.getId());
        }
        hideUrgentBanner();
    }

    private void startAdminPolling() {
        stopAdminPolling();
        adminRefreshTimeline = new Timeline(
                new KeyFrame(Duration.seconds(15), event -> refreshAdminComplaints())
        );
        adminRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        adminRefreshTimeline.play();
    }

    private void stopAdminPolling() {
        if (adminRefreshTimeline != null) {
            adminRefreshTimeline.stop();
            adminRefreshTimeline = null;
        }
    }

    private void refreshAdminComplaints() {
        if (adminRefreshInProgress || currentUser == null
                || !("ADMIN".equalsIgnoreCase(currentUser.role)
                || "admin".equalsIgnoreCase(currentUser.studentId))) {
            return;
        }

        adminRefreshInProgress = true;
        Task<List<ComplaintData>> task = new Task<>() {
            @Override
            protected List<ComplaintData> call() throws Exception {
                return ApiClient.fetchAllComplaints();
            }
        };
        task.setOnSucceeded(event -> {
            adminRefreshInProgress = false;
            if (currentUser == null
                    || !("ADMIN".equalsIgnoreCase(currentUser.role)
                    || "admin".equalsIgnoreCase(currentUser.studentId))) {
                return;
            }
            List<ComplaintData> fetched = task.getValue();
            List<ComplaintData> newUrgentComplaints = new ArrayList<>();
            for (ComplaintData complaint : fetched) {
                if (knownComplaintIds.add(complaint.getId()) && getComplaintTags(complaint).contains("#긴급")) {
                    newUrgentComplaints.add(complaint);
                }
            }
            dbList.setAll(fetched);
            if (!newUrgentComplaints.isEmpty()) {
                showUrgentNotification(newUrgentComplaints);
            }
        });
        task.setOnFailed(event -> {
            adminRefreshInProgress = false;
            if (currentUser == null) return;
            showNotification("민원 목록을 새로고침하지 못했습니다: "
                    + task.getException().getMessage(), false);
        });

        Thread refreshThread = new Thread(task, "admin-complaint-refresh");
        refreshThread.setDaemon(true);
        refreshThread.start();
    }

    private void showUrgentNotification(List<ComplaintData> complaints) {
        String details = complaints.stream()
                .map(complaint -> "#" + complaint.getId() + " " + complaint.getLocation())
                .reduce((first, second) -> first + "\n" + second)
                .orElse("");
        String message = "#긴급 민원이 등록되었습니다.\n" + details;
        showNotification(message, true);

        Alert alert = new Alert(Alert.AlertType.WARNING, message);
        alert.initOwner(window);
        alert.initModality(Modality.NONE);
        alert.setHeaderText("긴급 민원 알림");
        alert.show();
    }

    private void showNotification(String message, boolean urgent) {
        if (urgentBanner == null) return;
        urgentBanner.setText(message);
        urgentBanner.getStyleClass().removeAll("urgent-banner", "error-banner");
        urgentBanner.getStyleClass().add(urgent ? "urgent-banner" : "error-banner");
        urgentBanner.setManaged(true);
        urgentBanner.setVisible(true);
    }

    private void hideUrgentBanner() {
        if (urgentBanner == null) return;
        urgentBanner.setVisible(false);
        urgentBanner.setManaged(false);
        urgentBanner.setText("");
    }

    private void loadReadState(String userId) {
        readComplaintIds.clear();
        if (userId == null || userId.isBlank()) return;
        String stored = preferences.get(readStateKey(userId), "");
        if (!stored.isBlank()) {
            readComplaintIds.addAll(Arrays.asList(stored.split(",")));
        }
        updateReadRowStyles();
    }

    private String readStateKey(String userId) {
        return "read-complaints-" + userId;
    }

    private void markComplaintRead(ComplaintData complaint) {
        if (!readComplaintIds.add(complaint.getId())) return;
        if (currentUser != null && currentUser.studentId != null) {
            preferences.put(readStateKey(currentUser.studentId), String.join(",", readComplaintIds));
        }
        updateReadRowStyles();
    }

    private void updateReadRowStyles() {
        for (TableView<ComplaintData> table : complaintTables) {
            for (javafx.scene.Node node : table.lookupAll(".table-row-cell")) {
                if (node instanceof TableRow<?> row) {
                    Object item = row.getItem();
                    row.pseudoClassStateChanged(
                            READ_ROW,
                            item instanceof ComplaintData complaint
                                    && readComplaintIds.contains(complaint.getId())
                    );
                }
            }
        }
    }

    private void openComplaintDetails(ComplaintData complaint) {
        markComplaintRead(complaint);
        showDetailPopup(complaint);
    }

    private void showDetailPopup(ComplaintData data) {
        Stage detailStage = new Stage();
        detailStage.initModality(Modality.APPLICATION_MODAL);
        detailStage.initOwner(window);
        detailStage.setTitle("민원 상세 보기");

        VBox layout = new VBox(15);
        layout.setPadding(new Insets(25));
        layout.getStyleClass().add("bg-pane");

        Label title = new Label("민원 상세 정보");
        title.getStyleClass().add("title-label");

        VBox card = new VBox(12);
        card.setPadding(new Insets(20));
        card.getStyleClass().add("card");

        GridPane grid = new GridPane();
        grid.setHgap(15); grid.setVgap(12);

        grid.add(new Label("• 장소:"), 0, 0); grid.add(new Label(data.getLocation()), 1, 0);
        grid.add(new Label("• 비품/원인:"), 0, 1); grid.add(new Label(data.getItem() + " / " + data.getReason()), 1, 1);
        grid.add(new Label("• 해시태그:"), 0, 2); grid.add(new Label(data.getTag().isEmpty() ? "없음" : data.getTag()), 1, 2);
        grid.add(new Label("• 첨부사진:"), 0, 3); grid.add(new Label(data.getPhoto()), 1, 3);

        card.getChildren().add(grid);

        // 첨부 이미지 미리보기 (클릭 시 확대 보기)
        byte[] imgBytes = ApiClient.fetchImageBytes(data.getImageId());
        if (imgBytes != null && imgBytes.length > 0) {
            Image img = new Image(new ByteArrayInputStream(imgBytes));
            ImageView preview = new ImageView(img);
            preview.setFitWidth(360);
            preview.setFitHeight(200);
            preview.setPreserveRatio(true);
            preview.setStyle("-fx-cursor: hand;");

            preview.setOnMouseClicked(ev -> {
                Stage imgStage = new Stage();
                imgStage.initModality(Modality.APPLICATION_MODAL);
                imgStage.initOwner(detailStage);
                imgStage.setTitle(data.getPhoto());

                ImageView fullView = new ImageView(img);
                fullView.setPreserveRatio(true);
                fullView.setFitWidth(800);
                fullView.setFitHeight(600);

                StackPane root = new StackPane(fullView);
                root.setPadding(new Insets(15));
                imgStage.setScene(new Scene(root));
                imgStage.show();
            });

            Label hint = new Label("※ 사진을 클릭하면 크게 볼 수 있습니다.");
            hint.setStyle("-fx-font-size: 11px; -fx-text-fill: gray;");
            card.getChildren().addAll(preview, hint);
        }

        Label contentTitle = new Label("• 상세 내용:");
        TextArea contentArea = new TextArea(data.getContent());
        contentArea.getStyleClass().add("detail-text-area");
        contentArea.setEditable(false);
        contentArea.setWrapText(true);
        contentArea.setPrefRowCount(3);

        Label answerTitle = new Label("관리자 답변");
        answerTitle.getStyleClass().add("detail-section-title");

        String answerText = data.getAnswer().isEmpty() ? "현재 확인 중이거나 답변 대기 중입니다." : data.getAnswer();
        TextArea answerArea = new TextArea(answerText);
        answerArea.getStyleClass().addAll("detail-text-area",
                data.getAnswer().isEmpty() ? "pending-answer" : "saved-answer");
        answerArea.setEditable(false);
        answerArea.setWrapText(true);
        answerArea.setPrefRowCount(2);

        card.getChildren().addAll(contentTitle, contentArea, answerTitle, answerArea);

        ScrollPane scrollPane = new ScrollPane(card);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background-color: transparent;");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        Button closeBtn = new Button("닫기");
        closeBtn.getStyleClass().add("primary-btn");
        closeBtn.setMaxWidth(Double.MAX_VALUE);
        closeBtn.setOnAction(e -> detailStage.close());

        layout.getChildren().addAll(title, scrollPane, closeBtn);

        Scene scene = new Scene(layout, 520, 650);
        loadCSS(scene);
        detailStage.setScene(scene);
        detailStage.showAndWait();
    }

    private void showAlert(Alert.AlertType type, String msg) {
        Alert alert = createAlert(type, msg);
        alert.showAndWait();
    }

    private Alert createAlert(Alert.AlertType type, String msg) {
        Alert alert = new Alert(type, msg);
        alert.initOwner(window);
        alert.initModality(Modality.WINDOW_MODAL);
        alert.setHeaderText(null);
        return alert;
    }

    private void loadCSS(Scene scene) {
        try {
            String css = getClass().getResource("/style.css").toExternalForm();
            scene.getStylesheets().add(css);
        } catch (Exception e) { System.out.println("style.css 누락"); }
        if (darkMode) {
            scene.getRoot().getStyleClass().add("dark-mode");
        }
    }

    private TableView<ComplaintData> createTableView() {
        TableView<ComplaintData> table = new TableView<>();
        table.setPrefHeight(450);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        complaintTables.add(table);

        TableColumn<ComplaintData, String> colId = new TableColumn<>("번호");
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colId.setPrefWidth(55);

        TableColumn<ComplaintData, String> colLoc = new TableColumn<>("장소");
        colLoc.setCellValueFactory(new PropertyValueFactory<>("location"));
        colLoc.setPrefWidth(210);

        TableColumn<ComplaintData, String> colItem = new TableColumn<>("비품");
        colItem.setCellValueFactory(new PropertyValueFactory<>("item"));
        colItem.setPrefWidth(90);

        TableColumn<ComplaintData, String> colReason = new TableColumn<>("고장원인");
        colReason.setCellValueFactory(new PropertyValueFactory<>("reason"));
        colReason.setPrefWidth(90);

        TableColumn<ComplaintData, String> colStatus = new TableColumn<>("상태");
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        colStatus.setPrefWidth(80);

        TableColumn<ComplaintData, String> colLikes = new TableColumn<>("공감 수");
        colLikes.setCellValueFactory(new PropertyValueFactory<>("likes"));
        colLikes.setPrefWidth(65);

        TableColumn<ComplaintData, String> colAnswer = new TableColumn<>("관리자 답변");
        colAnswer.setCellValueFactory(new PropertyValueFactory<>("answer"));
        colAnswer.setPrefWidth(235);

        table.getColumns().addAll(colId, colLoc, colItem, colReason, colStatus, colLikes, colAnswer);

        for (TableColumn<?, ?> col : table.getColumns()) {
            col.setResizable(true);
            col.setReorderable(false);
        }

        table.setRowFactory(tv -> {
            TableRow<ComplaintData> row = new TableRow<>();
            row.itemProperty().addListener((observable, oldValue, newValue) ->
                    row.pseudoClassStateChanged(
                            READ_ROW,
                            newValue != null && readComplaintIds.contains(newValue.getId())
                    ));
            row.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
                if (!row.isEmpty() && row.isSelected() && event.isPrimaryButtonDown()) {
                    table.getSelectionModel().clearSelection();
                    event.consume();
                }
            });
            return row;
        });

        return table;
    }

    public static class ComplaintData {
        private final SimpleStringProperty id, location, item, reason, status, likes;
        private final SimpleStringProperty tag, photo, content, answer;
        private boolean sympathized;
        private long imageId = -1L;

        public long getImageId() { return imageId; }
        public void setImageId(long imageId) { this.imageId = imageId; }

        public ComplaintData(String id, String location, String item, String reason, String status, String likes, String tag, String photo, String content, String answer) {
            this.id = new SimpleStringProperty(id);
            this.location = new SimpleStringProperty(location);
            this.item = new SimpleStringProperty(item);
            this.reason = new SimpleStringProperty(reason);
            this.status = new SimpleStringProperty(status);
            this.likes = new SimpleStringProperty(likes);
            this.tag = new SimpleStringProperty(tag);
            this.photo = new SimpleStringProperty(photo);
            this.content = new SimpleStringProperty(content);
            this.answer = new SimpleStringProperty(answer);
            this.sympathized = false;
        }

        public String getId() { return id.get(); }
        public String getLocation() { return location.get(); }
        public String getItem() { return item.get(); }
        public String getReason() { return reason.get(); }
        public String getStatus() { return status.get(); }
        public String getLikes() { return likes.get(); }
        public String getTag() { return tag.get(); }
        public String getPhoto() { return photo.get(); }
        public String getContent() { return content.get(); }
        public String getAnswer() { return answer.get(); }
        public boolean isSympathized() { return sympathized; }

        public void setStatus(String val) { status.set(val); }
        public void setLikes(String val) { likes.set(val); }
        public void setAnswer(String val) { answer.set(val); }
        public void setSympathized(boolean val) { this.sympathized = val; }

        public SimpleStringProperty statusProperty() { return status; }
        public SimpleStringProperty likesProperty() { return likes; }
        public SimpleStringProperty answerProperty() { return answer; }
    }

    @Override
    public void stop() {
        stopAdminPolling();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
