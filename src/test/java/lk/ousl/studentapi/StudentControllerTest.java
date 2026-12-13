package lk.ousl.studentapi;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StudentControllerTest {

    private final StudentRepository repository = mock(StudentRepository.class);
    private final StudentController controller = new StudentController(repository);

    private Student sample(Long id, String name, String course) {
        Student s = new Student();
        s.setId(id);
        s.setName(name);
        s.setCourse(course);
        return s;
    }

    @Test
    void getAllReturnsAllStudents() {
        when(repository.findAll()).thenReturn(List.of(sample(1L, "Sachintha", "Cloud")));

        List<Student> result = controller.getAll();

        assertEquals(1, result.size());
        assertEquals("Sachintha", result.get(0).getName());
    }

    @Test
    void createSavesStudent() {
        Student input = sample(null, "Amila", "DevOps");
        when(repository.save(input)).thenReturn(sample(2L, "Amila", "DevOps"));

        Student created = controller.create(input);

        assertEquals(2L, created.getId());
        verify(repository).save(input);
    }

    @Test
    void getByIdReturnsNotFoundWhenMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertEquals(404, controller.getById(99L).getStatusCode().value());
    }

    @Test
    void deleteReturnsNoContentWhenExists() {
        when(repository.existsById(1L)).thenReturn(true);

        assertEquals(204, controller.delete(1L).getStatusCode().value());
        verify(repository).deleteById(1L);
    }
}
