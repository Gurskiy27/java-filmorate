
package ru.yandex.practicum.filmorate.storage.mpa;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Mpa;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@JdbcTest
@Import(MpaDbStorage.class)
class MpaDbStorageTest {

    @Autowired
    private MpaDbStorage mpaStorage;

    @Test
    void shouldFindAllMpa() {
        List<Mpa> mpaList = mpaStorage.findAll();

        assertThat(mpaList).isNotEmpty();
        assertThat(mpaList).extracting(Mpa::getName)
                .contains("G", "PG", "PG-13", "R", "NC-17");
    }

    @Test
    void shouldFindMpaById() {
        Mpa mpa = mpaStorage.findById(1);

        assertThat(mpa.getId()).isEqualTo(1);
        assertThat(mpa.getName()).isEqualTo("G");
    }

    @Test
    void shouldThrowExceptionWhenMpaNotFound() {
        assertThatThrownBy(() -> mpaStorage.findById(999))
                .isInstanceOf(NotFoundException.class);
    }
}
