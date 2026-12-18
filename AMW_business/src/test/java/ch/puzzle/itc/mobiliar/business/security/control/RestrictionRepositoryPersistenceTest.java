package ch.puzzle.itc.mobiliar.business.security.control;

import ch.puzzle.itc.mobiliar.business.security.entity.Action;
import ch.puzzle.itc.mobiliar.business.security.entity.PermissionEntity;
import ch.puzzle.itc.mobiliar.business.security.entity.ResourceTypePermission;
import ch.puzzle.itc.mobiliar.business.security.entity.RestrictionEntity;
import ch.puzzle.itc.mobiliar.business.security.entity.RoleEntity;
import ch.puzzle.itc.mobiliar.business.security.entity.UserRestrictionEntity;
import ch.puzzle.itc.mobiliar.test.testrunner.PersistenceTestExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(PersistenceTestExtension.class)
public class RestrictionRepositoryPersistenceTest {
    @PersistenceContext
    EntityManager entityManager;

    @Test
    public void shouldFindOnlySurplusExactGrantsIncludingNullableFieldsAndUserIdentity() {
        PermissionEntity permission = new PermissionEntity();
        permission.setValue("RESOURCE");
        entityManager.persist(permission);
        UserRestrictionEntity firstUser = new UserRestrictionEntity("first");
        UserRestrictionEntity secondUser = new UserRestrictionEntity("second");
        entityManager.persist(firstUser);
        entityManager.persist(secondUser);
        RoleEntity role = new RoleEntity();
        role.setName("team");
        entityManager.persist(role);

        persist(permission, null, firstUser, Action.ALL, ResourceTypePermission.ANY);
        RestrictionEntity userDuplicate = persist(permission, null, firstUser, Action.ALL, ResourceTypePermission.ANY);
        RestrictionEntity thirdCopy = persist(permission, null, firstUser, Action.ALL, ResourceTypePermission.ANY);
        persist(permission, null, secondUser, Action.ALL, ResourceTypePermission.ANY);
        persist(permission, role, null, Action.ALL, ResourceTypePermission.ANY);
        RestrictionEntity roleDuplicate = persist(permission, role, null, Action.ALL, ResourceTypePermission.ANY);
        persist(permission, role, null, Action.UPDATE, ResourceTypePermission.ANY);
        persist(permission, role, null, Action.ALL, ResourceTypePermission.DEFAULT_ONLY);
        entityManager.flush();

        RestrictionRepository repository = new RestrictionRepository();
        repository.entityManager = entityManager;
        assertEquals(List.of(userDuplicate.getId(), thirdCopy.getId(), roleDuplicate.getId()),
                repository.findDuplicateRestrictions().stream().map(RestrictionEntity::getId).collect(Collectors.toList()));
    }

    private RestrictionEntity persist(PermissionEntity permission, RoleEntity role, UserRestrictionEntity user,
                                      Action action, ResourceTypePermission typePermission) {
        RestrictionEntity restriction = new RestrictionEntity();
        restriction.setPermission(permission);
        restriction.setRole(role);
        restriction.setUser(user);
        restriction.setAction(action);
        restriction.setResourceTypePermission(typePermission);
        entityManager.persist(restriction);
        return restriction;
    }
}
