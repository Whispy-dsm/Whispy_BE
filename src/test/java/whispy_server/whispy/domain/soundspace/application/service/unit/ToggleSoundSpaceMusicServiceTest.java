package whispy_server.whispy.domain.soundspace.application.service.unit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;
import whispy_server.whispy.domain.music.application.port.out.QueryMusicPort;
import whispy_server.whispy.domain.soundspace.application.port.out.DeleteSoundSpaceMusicPort;
import whispy_server.whispy.domain.soundspace.application.port.out.QuerySoundSpaceMusicPort;
import whispy_server.whispy.domain.soundspace.application.port.out.SaveSoundSpaceMusicPort;
import whispy_server.whispy.domain.soundspace.application.service.ToggleSoundSpaceMusicService;
import whispy_server.whispy.domain.user.application.port.in.UserFacadeUseCase;
import whispy_server.whispy.domain.user.model.User;
import whispy_server.whispy.domain.user.model.types.Gender;
import whispy_server.whispy.global.security.jwt.domain.entity.types.Role;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * ToggleSoundSpaceMusicService의 단위 테스트 클래스
 *
 * 사운드스페이스 음악 토글 서비스를 검증합니다.
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ToggleSoundSpaceMusicService 테스트")
class ToggleSoundSpaceMusicServiceTest {

    @InjectMocks
    private ToggleSoundSpaceMusicService service;

    @Mock
    private SaveSoundSpaceMusicPort saveSoundSpaceMusicPort;

    @Mock
    private QuerySoundSpaceMusicPort querySoundSpaceMusicPort;

    @Mock
    private DeleteSoundSpaceMusicPort deleteSoundSpaceMusicPort;

    @Mock
    private UserFacadeUseCase userFacadeUseCase;

    @Mock
    private QueryMusicPort queryMusicPort;

    @Test
    @DisplayName("사운드스페이스에 음악을 추가할 수 있다")
    void execute() {
        given(userFacadeUseCase.currentUser()).willReturn(testUser());
        given(queryMusicPort.existsById(10L)).willReturn(true);
        given(querySoundSpaceMusicPort.existsByUserIdAndMusicId(1L, 10L)).willReturn(false);

        service.execute(10L);

        verify(saveSoundSpaceMusicPort).save(any());
    }

    /**
     * 이미 사운드 스페이스에 담긴 음악은 같은 토글 API에서 삭제 포트로 위임되어야 한다.
     */
    @Test
    @DisplayName("사운드스페이스에 이미 담긴 음악은 제거할 수 있다")
    void executeWhenMusicAlreadyExistsThenDelete() {
        given(userFacadeUseCase.currentUser()).willReturn(testUser());
        given(queryMusicPort.existsById(10L)).willReturn(true);
        given(querySoundSpaceMusicPort.existsByUserIdAndMusicId(1L, 10L)).willReturn(true);

        service.execute(10L);

        verify(deleteSoundSpaceMusicPort).deleteByUserIdAndMusicId(1L, 10L);
        verify(saveSoundSpaceMusicPort, never()).save(any());
    }

    /**
     * JPA 파생 delete 메서드 호출이 실제 EntityManager 트랜잭션 안에서 실행되도록
     * 서비스 메서드에 트랜잭션 경계가 남아 있는지 검증한다.
     */
    @Test
    @DisplayName("토글 유스케이스는 삭제 분기를 위해 트랜잭션 경계를 가진다")
    void executeHasTransactionalBoundary() throws NoSuchMethodException {
        Method execute = ToggleSoundSpaceMusicService.class.getMethod("execute", Long.class);

        Transactional transactional = execute.getAnnotation(Transactional.class);

        assertNotNull(transactional);
    }

    /**
     * 토글 시나리오에서 인증된 현재 사용자로 사용할 고정 사용자 fixture를 만든다.
     */
    private User testUser() {
        return new User(
                1L,
                "test@test.com",
                "pw",
                "name",
                null,
                Gender.MALE,
                Role.USER,
                null,
                null,
                LocalDateTime.now()
        );
    }
}
