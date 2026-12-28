package kr.ac.kookmin.stream.api.app.welfare.chat;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import kr.ac.kookmin.stream.api.app.AppApiUser;
import kr.ac.kookmin.stream.api.app.welfare.chat.request.ChatMessageCreateRequest;
import kr.ac.kookmin.stream.api.app.welfare.chat.response.ChatFaqResponse;
import kr.ac.kookmin.stream.api.common.dto.ApiResponse;
import kr.ac.kookmin.stream.api.common.openapi.ApiErrorCode;
import kr.ac.kookmin.stream.common.CommonErrorCode;
import kr.ac.kookmin.stream.welfare.domain.chat.domain.ChatFaq;

/**
 * 학생 앱 챗봇 API의 문서 명세. 구현은 {@link AppChatController}가 맡는다.
 * <p>
 * <b>질문 보내기만 {@code ApiResponse} 껍데기를 쓰지 않는다.</b> 답변이 조각으로 나눠 오므로 한 번 감싸는 껍데기를 붙일 자리가 없다.
 * 그래서 에러가 두 갈래로 갈린다.
 * <ul>
 *   <li>스트림 시작 <b>전</b>(검증·인증 실패) — 다른 API와 같은 {@code ApiResponse} 에러와 상태 코드</li>
 *   <li>스트림 시작 <b>후</b>(AI 서버 실패·타임아웃) — {@code event: error}. 첫 바이트가 나간 뒤에는 상태 코드를 바꿀 수 없다</li>
 * </ul>
 */
@Tag(name = "챗봇", description = "학생 앱 챗봇 질문·답변")
public interface AppChatApi {

    /**
     * 질문을 보내고 답변을 SSE로 받는다. 응답은 {@code text/event-stream}이고 이벤트는 네 종류다.
     * <pre>
     * event: delta   data: { "text": "부분 응답" }     0회 이상 반복
     * event: bubble  data: {}                          여기서부터 새 말풍선
     * event: done    data: {}                          정상 종료
     * event: error   data: { "message": "오류 안내" }   실패
     * </pre>
     * 조각이 줄바꿈 중간에서 끊길 수 있어 프론트가 빈 줄을 직접 찾지 않도록 서버가 문단 경계마다 {@code bubble}을 보낸다.
     */
    @Operation(summary = "챗봇 질문 전송 (SSE)",
        description = "질문을 보내고 답변을 조각으로 받는다. 응답은 JSON 한 번이 아니라 "
            + "text/event-stream이며 delta·bubble·done·error 네 이벤트가 온다. "
            + "지난 대화는 서버가 DB에서 꺼내 함께 보내므로 요청에는 이번 질문만 담는다. "
            + "채팅방에 들어올 때 프론트가 UUID로 conversationId를 만들어 그 방의 질문마다 같은 값을 보낸다. "
            + "이력은 같은 conversationId의 최근 10개만 붙는다.")
    @ApiErrorCode(type = CommonErrorCode.class, codes = {"INVALID_INPUT", "RATE_LIMIT_EXCEEDED", "SERVICE_UNAVAILABLE"})
    void sendMessage(AppApiUser apiUser, ChatMessageCreateRequest request, HttpServletResponse response)
        throws IOException;

    @Operation(summary = "추천 질문 목록 조회",
        description = "챗봇 진입 화면에 보여 줄 추천 질문을 등록 순서대로 조회한다. 최대 " + ChatFaq.MAX_COUNT
            + "개이고, 없으면 빈 목록이다. 누르면 question을 그대로 질문 보내기 API로 보내면 된다.")
    ApiResponse<List<ChatFaqResponse>> getFaqs(AppApiUser apiUser);
}
