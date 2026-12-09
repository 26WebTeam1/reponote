package team.ft.reponote;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import team.ft.reponote.image.service.ImageService;
import team.ft.reponote.user.service.UserService;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProfileImageApiTest {
  @jakarta.persistence.PersistenceContext jakarta.persistence.EntityManager entities;
  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate db;
  @Autowired ImageService images;
  @Autowired UserService users;
  @BeforeEach void setup() {
    for (long id : new long[]{911,912})
      db.update("insert into ft2_users(id,github_id,login,nickname,avatar_url,access_token,profile_ready,created_at) values(?,?,?,?,?,'unused',true,CURRENT_TIMESTAMP)",id,id,"image"+id,"image"+id,"https://example.com/avatar.png");
  }
  MockMultipartFile picture() throws Exception {
    var bytes = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"png",bytes);
    return new MockMultipartFile("file","profile.png","image/png",bytes.toByteArray());
  }
  @Test void replacementRemovesOldBytesAndPreservesOtherUsers() throws Exception {
    var old = images.upload(911,picture(),null);
    var other = images.upload(912,picture(),null);
    entities.clear();
    mvc.perform(multipart("/api/images").file(picture()).with(user("test")).with(csrf()).sessionAttr("userId",911L)).andExpect(status().isOk());
    assertEquals(0,db.queryForObject("select count(*) from ft2_image_contents where image_id=?",Integer.class,old.id()));
    assertEquals(1,db.queryForObject("select count(*) from ft2_images where user_id=911",Integer.class));
    assertNotNull(images.get(912,other.id()));
  }
  @Test void invalidReplacementPreservesCurrentImage() throws Exception {
    var old = images.upload(911,picture(),null);
    mvc.perform(multipart("/api/images").file(new MockMultipartFile("file","bad.png","image/png",new byte[]{1,2,3})).with(user("test")).with(csrf()).sessionAttr("userId",911L)).andExpect(status().isBadRequest());
    assertNotNull(images.get(911,old.id()));
  }
  @Test void projectUploadIsRejectedAndPreservesProfileImage() throws Exception {
    var old = images.upload(911,picture(),null);
    mvc.perform(multipart("/api/images").file(picture()).param("projectId","123")
        .with(user("test")).with(csrf()).sessionAttr("userId",911L))
        .andExpect(status().isBadRequest());
    assertNotNull(images.get(911,old.id()));
    assertEquals(1,db.queryForObject("select count(*) from ft2_images where user_id=911",Integer.class));
  }
  @Test void deleteRestoresGithubAvatarAndIsIdempotent() throws Exception {
    var own = images.upload(911,picture(),null);
    var other = images.upload(912,picture(),null);
    entities.clear();
    for (int i=0;i<2;i++) mvc.perform(delete("/api/images/profile").with(user("test")).with(csrf()).sessionAttr("userId",911L)).andExpect(status().isNoContent());
    assertEquals("https://example.com/avatar.png",users.profile(911).photo());
    assertEquals(0,db.queryForObject("select count(*) from ft2_image_contents where image_id=?",Integer.class,own.id()));
    assertNotNull(images.get(912,other.id()));
  }
  @Test void deleteRequiresSessionAndCsrf() throws Exception {
    mvc.perform(delete("/api/images/profile").with(user("test")).with(csrf())).andExpect(status().isUnauthorized());
    mvc.perform(delete("/api/images/profile").with(user("test")).sessionAttr("userId",911L)).andExpect(status().isForbidden());
  }
}
