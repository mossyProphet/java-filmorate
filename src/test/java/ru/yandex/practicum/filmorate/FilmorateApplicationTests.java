package ru.yandex.practicum.filmorate;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.User;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class FilmorateApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void contextLoads() {
    }

    // ---------- helper methods ----------

    private User newUser(String email, String login, String name) {
        User user = new User();
        user.setEmail(email);
        user.setLogin(login);
        user.setName(name);
        user.setBirthday(LocalDate.of(1990, 1, 1));
        return user;
    }

    private Film newFilm(String name) {
        Film film = new Film();
        film.setName(name);
        film.setDescription("description");
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(120);
        return film;
    }

    private int createUserAndGetId(String email, String login) throws Exception {
        MvcResult result = mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newUser(email, login, login))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), User.class).getId();
    }

    private int createFilmAndGetId(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newFilm(name))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), Film.class).getId();
    }

    // ---------- films ----------

    @Test
    void shouldCreateAndGetFilm() throws Exception {
        int id = createFilmAndGetId("Inception");

        mockMvc.perform(get("/films/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Inception"));
    }

    @Test
    void shouldReturn400WhenFilmInvalid() throws Exception {
        Film film = new Film();
        film.setName("");
        film.setReleaseDate(LocalDate.of(2000, 1, 1));
        film.setDuration(120);

        mockMvc.perform(post("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(film)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn404WhenFilmNotFound() throws Exception {
        mockMvc.perform(get("/films/{id}", 999))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn404WhenUpdateUnknownFilm() throws Exception {
        Film film = newFilm("Unknown");
        film.setId(999);

        mockMvc.perform(put("/films")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(film)))
                .andExpect(status().isNotFound());
    }

    // ---------- users ----------

    @Test
    void shouldCreateUserAndSetNameFromLogin() throws Exception {
        User user = newUser("a@b.com", "login", null);

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("login"));
    }

    @Test
    void shouldReturn400WhenUserInvalid() throws Exception {
        User user = new User();
        user.setEmail("not-an-email");
        user.setLogin("login");

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(user)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn404WhenUserNotFound() throws Exception {
        mockMvc.perform(get("/users/{id}", 999))
                .andExpect(status().isNotFound());
    }

    // ---------- friends ----------

    @Test
    void shouldAddFriendsSymmetrically() throws Exception {
        int u1 = createUserAndGetId("a@b.com", "alice");
        int u2 = createUserAndGetId("c@d.com", "bob");

        mockMvc.perform(put("/users/{id}/friends/{friendId}", u1, u2))
                .andExpect(status().isOk());

        mockMvc.perform(get("/users/{id}/friends", u1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(u2));

        mockMvc.perform(get("/users/{id}/friends", u2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(u1));
    }

    @Test
    void shouldNotDuplicateFriend() throws Exception {
        int u1 = createUserAndGetId("a@b.com", "alice");
        int u2 = createUserAndGetId("c@d.com", "bob");

        mockMvc.perform(put("/users/{id}/friends/{friendId}", u1, u2))
                .andExpect(status().isOk());
        mockMvc.perform(put("/users/{id}/friends/{friendId}", u1, u2))
                .andExpect(status().isOk());

        mockMvc.perform(get("/users/{id}/friends", u1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void shouldRemoveFriend() throws Exception {
        int u1 = createUserAndGetId("a@b.com", "alice");
        int u2 = createUserAndGetId("c@d.com", "bob");

        mockMvc.perform(put("/users/{id}/friends/{friendId}", u1, u2))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/users/{id}/friends/{friendId}", u1, u2))
                .andExpect(status().isOk());

        mockMvc.perform(get("/users/{id}/friends", u1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/users/{id}/friends", u2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void shouldReturnCommonFriends() throws Exception {
        int u1 = createUserAndGetId("a@b.com", "alice");
        int u2 = createUserAndGetId("c@d.com", "bob");
        int common = createUserAndGetId("e@f.com", "carol");

        mockMvc.perform(put("/users/{id}/friends/{friendId}", u1, common)).andExpect(status().isOk());
        mockMvc.perform(put("/users/{id}/friends/{friendId}", u2, common)).andExpect(status().isOk());

        mockMvc.perform(get("/users/{id}/friends/common/{otherId}", u1, u2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(common));
    }

    @Test
    void shouldReturn404WhenAddingUnknownFriend() throws Exception {
        int u1 = createUserAndGetId("a@b.com", "alice");

        mockMvc.perform(put("/users/{id}/friends/{friendId}", u1, 999))
                .andExpect(status().isNotFound());
    }

    // ---------- likes & popular ----------

    @Test
    void shouldAddLikeAndReturnPopular() throws Exception {
        int f1 = createFilmAndGetId("Film 1");
        int f2 = createFilmAndGetId("Film 2");
        int u1 = createUserAndGetId("a@b.com", "alice");
        int u2 = createUserAndGetId("c@d.com", "bob");

        mockMvc.perform(put("/films/{id}/like/{userId}", f2, u1)).andExpect(status().isOk());
        mockMvc.perform(put("/films/{id}/like/{userId}", f2, u2)).andExpect(status().isOk());
        mockMvc.perform(put("/films/{id}/like/{userId}", f1, u1)).andExpect(status().isOk());

        mockMvc.perform(get("/films/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(f2))
                .andExpect(jsonPath("$[1].id").value(f1));
    }

    @Test
    void shouldRespectCountInPopular() throws Exception {
        int f1 = createFilmAndGetId("Film 1");
        int f2 = createFilmAndGetId("Film 2");
        int u1 = createUserAndGetId("a@b.com", "alice");

        mockMvc.perform(put("/films/{id}/like/{userId}", f1, u1)).andExpect(status().isOk());
        mockMvc.perform(put("/films/{id}/like/{userId}", f2, u1)).andExpect(status().isOk());

        mockMvc.perform(get("/films/popular").param("count", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void shouldRemoveLike() throws Exception {
        int f1 = createFilmAndGetId("Film 1");
        int u1 = createUserAndGetId("a@b.com", "alice");

        mockMvc.perform(put("/films/{id}/like/{userId}", f1, u1)).andExpect(status().isOk());
        mockMvc.perform(delete("/films/{id}/like/{userId}", f1, u1)).andExpect(status().isOk());

        mockMvc.perform(get("/films/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(f1));
    }

    @Test
    void shouldReturn404WhenLikingUnknownFilm() throws Exception {
        int u1 = createUserAndGetId("a@b.com", "alice");

        mockMvc.perform(put("/films/{id}/like/{userId}", 999, u1))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn404WhenLikingByUnknownUser() throws Exception {
        int f1 = createFilmAndGetId("Film 1");

        mockMvc.perform(put("/films/{id}/like/{userId}", f1, 999))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturn400WhenCountNegative() throws Exception {
        mockMvc.perform(get("/films/popular").param("count", "-1"))
                .andExpect(status().isBadRequest());
    }
}