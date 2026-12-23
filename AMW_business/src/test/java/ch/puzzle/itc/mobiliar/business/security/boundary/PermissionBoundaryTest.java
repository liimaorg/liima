/*
 * AMW - Automated Middleware allows you to manage the configurations of
 * your Java EE applications on an unlimited number of different environments
 * with various versions, including the automated deployment of those apps.
 * Copyright (C) 2013-2016 by Puzzle ITC
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package ch.puzzle.itc.mobiliar.business.security.boundary;

import static ch.puzzle.itc.mobiliar.business.security.entity.Action.ALL;
import static ch.puzzle.itc.mobiliar.business.security.entity.Action.CREATE;
import static ch.puzzle.itc.mobiliar.business.security.entity.Action.READ;
import static ch.puzzle.itc.mobiliar.business.security.entity.Action.UPDATE;
import static ch.puzzle.itc.mobiliar.business.security.entity.ResourceTypePermission.DEFAULT_ONLY;
import static ch.puzzle.itc.mobiliar.business.security.entity.ResourceTypePermission.NON_DEFAULT_ONLY;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import javax.persistence.EntityManager;
import javax.persistence.NoResultException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;

import ch.puzzle.itc.mobiliar.builders.ResourceEntityBuilder;
import ch.puzzle.itc.mobiliar.business.environment.boundary.ContextLocator;
import ch.puzzle.itc.mobiliar.business.environment.entity.ContextEntity;
import ch.puzzle.itc.mobiliar.business.releasing.entity.ReleaseEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.control.ResourceGroupRepository;
import ch.puzzle.itc.mobiliar.business.resourcegroup.control.ResourceRepository;
import ch.puzzle.itc.mobiliar.business.resourcegroup.control.ResourceTypeProvider;
import ch.puzzle.itc.mobiliar.business.resourcegroup.control.ResourceTypeRepository;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceGroupEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeEntity;
import ch.puzzle.itc.mobiliar.business.security.control.PermissionRepository;
import ch.puzzle.itc.mobiliar.business.security.control.PermissionService;
import ch.puzzle.itc.mobiliar.business.security.control.RestrictionRepository;
import ch.puzzle.itc.mobiliar.business.security.entity.Action;
import ch.puzzle.itc.mobiliar.business.security.entity.Permission;
import ch.puzzle.itc.mobiliar.business.security.entity.PermissionEntity;
import ch.puzzle.itc.mobiliar.business.security.entity.ResourceTypePermission;
import ch.puzzle.itc.mobiliar.business.security.entity.RestrictionEntity;
import ch.puzzle.itc.mobiliar.business.security.entity.RoleEntity;
import ch.puzzle.itc.mobiliar.business.security.entity.UserRestrictionEntity;
import ch.puzzle.itc.mobiliar.common.exception.AMWException;
import ch.puzzle.itc.mobiliar.common.util.DefaultResourceTypeDefinition;

public class PermissionBoundaryTest {

    @InjectMocks
    PermissionBoundary permissionBoundary;
    @Mock
    RestrictionRepository restrictionRepository;
    @Mock
    PermissionRepository permissionRepository;
    @Mock
    ContextLocator contextLocator;
    @Mock
    ResourceTypeRepository resourceTypeRepository;
    @Mock
    ResourceTypeProvider resourceTypeProvider;
    @Mock
    ResourceGroupRepository resourceGroupRepository;
    @Mock
    ResourceRepository resourceRepository;
    @Mock
    PermissionService permissionService;
    @Mock
    EntityManager entityManager;

    private PermissionEntity resourcePermission;
    private PermissionEntity resourceTypePermission;

    @BeforeEach
    public void setup() {
        permissionBoundary = new PermissionBoundary();
        restrictionRepository = Mockito.mock(RestrictionRepository.class);
        permissionBoundary.restrictionRepository = restrictionRepository;
        permissionRepository = Mockito.mock(PermissionRepository.class);
        permissionBoundary.permissionRepository = permissionRepository;
        contextLocator = Mockito.mock(ContextLocator.class);
        permissionBoundary.contextLocator = contextLocator;
        resourceTypeRepository = Mockito.mock(ResourceTypeRepository.class);
        permissionBoundary.resourceTypeRepository = resourceTypeRepository;
        resourceTypeProvider = Mockito.mock(ResourceTypeProvider.class);
        permissionBoundary.resourceTypeProvider = resourceTypeProvider;
        resourceGroupRepository = Mockito.mock(ResourceGroupRepository.class);
        permissionBoundary.resourceGroupRepository = resourceGroupRepository;
        resourceRepository = Mockito.mock(ResourceRepository.class);
        permissionBoundary.resourceRepository = resourceRepository;
        permissionService = Mockito.mock(PermissionService.class);
        permissionBoundary.permissionService = permissionService;
        entityManager = Mockito.mock(EntityManager.class);
        permissionBoundary.entityManager = entityManager;
        resourcePermission = new PermissionEntity();
        resourcePermission.setValue("RESOURCE");
        resourceTypePermission = new PermissionEntity();
        resourceTypePermission.setValue("RESOURCETYPE");
    }

    @Test
    public void shouldThrowAMWExceptionOnUpdateIfIdIsNull() throws AMWException {
        assertThrows(AMWException.class, () -> {
            // given // when // then
            permissionBoundary.updateRestriction(null, null, null, null, null, null, null, null, null, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnUpdateIfRestrictionCanNotBeFound() throws AMWException {
        // given
        when(restrictionRepository.find(1)).thenReturn(null);
        assertThrows(AMWException.class, () -> {
            // when // then
            permissionBoundary.updateRestriction(1, null, null, null, null, null, null, null, null, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnUpdateIfRolenameIsNull() throws AMWException {
        // given
        when(restrictionRepository.find(1)).thenReturn(new RestrictionEntity());
        assertThrows(AMWException.class, () -> {
            // when // then
            permissionBoundary.updateRestriction(1, null, null, null, null, null, null, null, null, true);
        });
    }

    @Test
    public void shouldNotCreateRoleOnMultiCreateIfRoleNameIsEmpty() throws AMWException {
        // given
        when(permissionRepository.getUserRestrictionByName("user")).thenReturn(new UserRestrictionEntity("user"));
        when(permissionRepository.getPermissionByName("valid")).thenReturn(resourcePermission);
        // when
        permissionBoundary.createMultipleRestrictions("", List.of("user", ""), List.of("valid"), null, null, null, null,
                List.of(Action.ALL), false, false);
        // then
        verify(permissionRepository, never()).createRole(any());
        verify(permissionRepository, never()).createUserRestriciton(any());
    }

    @Test
    public void shouldCreateRoleOnUpdateIfRoleCanNotBeFound() throws AMWException {
        // given
        when(restrictionRepository.find(1)).thenReturn(new RestrictionEntity());
        when(permissionRepository.getRoleByName("newRole")).thenReturn(null);
        when(permissionRepository.getPermissionByName("valid")).thenReturn(resourcePermission);
        // when
        permissionBoundary.updateRestriction(1, "newRole", null, "valid", null, null, null, null, null, true);
        // then
        verify(permissionRepository).createRole("newRole");
    }

    @Test
    public void shouldThrowAMWExceptionOnUpdateIfPermissionIsNull() throws AMWException {
        // given
        when(restrictionRepository.find(1)).thenReturn(new RestrictionEntity());
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        // when // then
        assertThrows(AMWException.class, () -> {
            permissionBoundary.updateRestriction(1, "existing", null, null, null, null, null, null, null, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnUpdateIfPermissionCanNotBeFound() throws AMWException {
        // given
        when(restrictionRepository.find(1)).thenReturn(new RestrictionEntity());
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("invalid")).thenReturn(null);
        // when // then
        assertThrows(AMWException.class, () -> {
            permissionBoundary.updateRestriction(1, "existing", null, "invalid", null, null, null, null, null, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnUpdateIfContextCanNotBeFound() throws AMWException {
        // given
        when(restrictionRepository.find(1)).thenReturn(new RestrictionEntity());
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        when(contextLocator.getContextByName("bad")).thenThrow(new NoResultException());
        // when // then
        assertThrows(AMWException.class, () -> {
            permissionBoundary.updateRestriction(1, "existing", null, "good", null, null, null, "bad", null, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnUpdateIfResourceTypeCanNotBeFound() throws AMWException {
        // given
        when(restrictionRepository.find(1)).thenReturn(new RestrictionEntity());
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        when(resourceTypeRepository.getByName("bad")).thenReturn(null);
        // when // then
        assertThrows(AMWException.class, () -> {
            permissionBoundary.updateRestriction(1, "existing", null, "good", null, "bad", null, null, null, true);
        });
    }

    @Test
    public void shouldUpdateIfContextAndActionAreNull() throws AMWException {
        // given
        when(restrictionRepository.find(1)).thenReturn(new RestrictionEntity());
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        // when
        permissionBoundary.updateRestriction(1, "existing", null, "good", null, null, null, null, null, true);
        // then
        verify(restrictionRepository).merge(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfRoleNameAndUserNameAreNull() throws AMWException {
        assertThrows(AMWException.class, () -> {
            // given // when // then
            permissionBoundary.createRestriction(null, null, null, null, null, null, null, null, false, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfUserNameIsEmpty() throws AMWException {
        assertThrows(AMWException.class, () -> {
            // given // when // then
            permissionBoundary.createRestriction(null, "", null, null, null, null, null, null, false, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfTrimmedUserNameIsEmpty() throws AMWException {
        assertThrows(AMWException.class, () -> {
            // given // when // then
            permissionBoundary.createRestriction(null, " ", null, null, null, null, null, null, false, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfUserNameHasLeadingSpaces() throws AMWException {
        assertThrows(AMWException.class, () -> {
            // given // when // then
            permissionBoundary.createRestriction(null, " invalid", null, null, null, null, null, null, false, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfRoleNameHasTrailingSpaces() throws AMWException {
        assertThrows(AMWException.class, () -> {
            // given // when // then
            permissionBoundary.createRestriction("invalid ", null, null, null, null, null, null, null, false, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfRoleNameHasLeadingSpaces() throws AMWException {
        assertThrows(AMWException.class, () -> {
            // given // when // then
            permissionBoundary.createRestriction(" invalid", null, null, null, null, null, null, null, false, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfUserNameHasTrailingSpaces() throws AMWException {
        assertThrows(AMWException.class, () -> {
            // given // when // then
            permissionBoundary.createRestriction(null, "invalid ", null, null, null, null, null, null, false, true);
        });
    }

    @Test
    public void shouldCreateRoleAndUserRestrictionOnCreateIfRoleCanNotBeFound() throws AMWException {
        // given
        when(permissionRepository.getRoleByName("newRole")).thenReturn(null);
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        // when
        permissionBoundary.createRestriction("newRole", null, "good", null, null, null, null, null, false, true);
        // then
        verify(permissionRepository).createRole("newRole");
        verify(restrictionRepository).create(any(RestrictionEntity.class));
    }

    @Test
    public void shouldCreateUserRestrictionAndRestrictionIfUserNameIsNotNull() throws AMWException {
        // given
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        // when
        permissionBoundary.createRestriction(null, "hans", "good", null, null, null, null, null, false, true);
        // then
        verify(permissionRepository).getUserRestrictionByName("hans");
        verify(permissionRepository).createUserRestriciton("hans");
        verify(restrictionRepository).create(any(RestrictionEntity.class));
    }

    @Test
    public void shouldAssignUserRestrictionAndCreateRestrictionIfUserNameHasBeenFound() throws AMWException {
        // given
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        when(permissionRepository.getUserRestrictionByName("fritz")).thenReturn(new UserRestrictionEntity());
        // when
        permissionBoundary.createRestriction(null, "fritz", "good", null, null, null, null, null, false, true);
        // then
        verify(permissionRepository, never()).createUserRestriciton(anyString());
        verify(restrictionRepository).create(any(RestrictionEntity.class));
    }

    @Test
    public void shouldCreateIfContextIsNull() throws AMWException {
        // given
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        // when
        permissionBoundary.createRestriction("existing", null, "good", null, null, null, null, CREATE, false, true);
        // then
        verify(restrictionRepository).create(any(RestrictionEntity.class));
    }

    @Test
    public void shouldCreateIfContextAndActionAreNull() throws AMWException {
        // given
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        // when
        permissionBoundary.createRestriction("existing", null, "good", null, null, null, null, null, false, true);
        // then
        verify(restrictionRepository).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldCheckIfCallerHasSimilarRestrictionIfHeWantsToDelegatePermission() throws AMWException {
        // given
        when(permissionService.hasPermissionToDelegatePermission(Permission.DEPLOYMENT, null, null, null, CREATE))
                .thenReturn(true);
        when(permissionRepository.getUserRestrictionByName("fed")).thenReturn(new UserRestrictionEntity());
        when(permissionRepository.getPermissionByName(anyString())).thenReturn(resourcePermission);
        // when
        permissionBoundary.createRestriction(null, "fred", "DEPLOYMENT", null, null, null, null, CREATE, true, true);
        // then
        verify(permissionService).hasPermissionToDelegatePermission(Permission.DEPLOYMENT, null, null, null, CREATE);
        verify(restrictionRepository).create(any(RestrictionEntity.class));
    }

    @Test
    public void shouldThrowAMWExceptionIfCallerIsNotAllowedToDelegatePermission() throws AMWException {
        // given
        when(permissionService.hasPermissionToDelegatePermission(Permission.DEPLOYMENT, null, null, null, CREATE))
                .thenReturn(false);
        when(permissionRepository.getUserRestrictionByName("fed")).thenReturn(new UserRestrictionEntity());
        // when
        assertThrows(AMWException.class, () -> {
            permissionBoundary.createRestriction(null, "fred", "DEPLOYMENT", null, null, null, null, CREATE, true,
                    true);
        });
        // then
        verify(permissionService).hasPermissionToDelegatePermission(Permission.DEPLOYMENT, null, null, null,
                CREATE);
        verify(restrictionRepository, never()).create(any(RestrictionEntity.class));
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfResourceIdCanNotBeFound() throws AMWException {
        // given
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        when(resourceGroupRepository.find(7)).thenReturn(null);
        // when // then
        assertThrows(AMWException.class, () -> {
            permissionBoundary.createRestriction("existing", null, "good", 7, null, null, null, null, false, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfResourceGroupAndResourceTypeAreSet() throws AMWException {
        // given
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        // when // then
        assertThrows(AMWException.class, () -> {
            permissionBoundary.createRestriction("existing", null, "good", 7, "bad", null, null, null, false, true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfResourceTypePermissionIsNotEmptyAndResourceGroupIsSet()
            throws AMWException {
        // given
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        // when // then
        assertThrows(AMWException.class, () -> {
            permissionBoundary.createRestriction("existing", null, "good", 7, null, DEFAULT_ONLY, null, null, false,
                    true);
        });
    }

    @Test
    public void shouldThrowAMWExceptionOnCreateIfResourceTypePermissionIsNotEmptyAndResourceTypeIsSet()
            throws AMWException {
        // given
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        // when // then
        assertThrows(AMWException.class, () -> {
            permissionBoundary.createRestriction("existing", null, "good", null, "bad", NON_DEFAULT_ONLY, null, null,
                    false, true);
        });
    }

    @Test
    public void shouldPreserveRestrictionPropertiesIfPermissionIsNotOld() throws AMWException {
        // given
        ContextEntity envX = new ContextEntity();
        envX.setName("X");
        RestrictionEntity restriction = new RestrictionEntity();
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(resourcePermission);
        when(contextLocator.getContextByName("X")).thenReturn(envX);
        // when
        permissionBoundary.validateRestriction("existing", null, "good", null, null,
                ResourceTypePermission.NON_DEFAULT_ONLY, "X", CREATE, restriction);
        // then
        assertThat(restriction.getResourceTypePermission(), is(ResourceTypePermission.NON_DEFAULT_ONLY));
        assertThat(restriction.getAction(), is(CREATE));
        assertThat(restriction.getContext(), is(envX));
        assertNull(restriction.getResourceGroup());
        assertNull(restriction.getResourceType());
    }

    @Test
    public void shouldResetRestrictionPropertiesIfPermissionIsOld() throws AMWException {
        // given
        PermissionEntity globalPerm = new PermissionEntity();
        globalPerm.setValue("APP_TAB");
        RestrictionEntity restriction = new RestrictionEntity();
        when(permissionRepository.getRoleByName("existing")).thenReturn(new RoleEntity());
        when(permissionRepository.getPermissionByName("good")).thenReturn(globalPerm);
        // when
        permissionBoundary.validateRestriction("existing", null, "good", 1, null,
                ResourceTypePermission.NON_DEFAULT_ONLY, "X", CREATE, restriction);
        // then
        assertThat(restriction.getResourceTypePermission(), is(ResourceTypePermission.ANY));
        assertThat(restriction.getAction(), is(ALL));
        assertNull(restriction.getContext());
        assertNull(restriction.getResourceGroup());
        assertNull(restriction.getResourceType());
    }

    @Test
    public void shouldThrowAMWExceptionIfRestrictionToBeDeletedCanNotBeFound() throws AMWException {
        assertThrows(AMWException.class, () -> {
            permissionBoundary.removeRestriction(21, true);
        });
    }

    @Test
    public void shouldRemoveRestrictionToBeDeleted() throws AMWException {
        // given
        when(restrictionRepository.find(42)).thenReturn(new RestrictionEntity());
        // when
        permissionBoundary.removeRestriction(42, true);
        // then
        verify(restrictionRepository).deleteRestrictionById(42);
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldInvokePermissionServiceIfPermissionHasBeenFound() {
        // given
        when(permissionService.hasPermission(Permission.RESOURCE)).thenReturn(true);
        // when
        boolean result = permissionBoundary.hasPermission("RESOURCE");
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE);
        assertTrue(result);
    }

    @Test
    public void shouldDelegatePermissionCheckToPermissionService() {
        // given
        when(permissionService.hasPermission(Permission.RESOURCE)).thenReturn(true);
        // when
        boolean result = permissionBoundary.hasPermission(Permission.RESOURCE);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE);
        assertTrue(result);
    }

    @Test
    public void shouldInvokePermissionServiceIfPermissionAndActionHaveBeenFound() {
        // given
        when(permissionService.hasPermission(Permission.RESOURCE, READ)).thenReturn(true);
        // when
        boolean result = permissionBoundary.hasPermission("RESOURCE", "READ");
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE, READ);
        assertTrue(result);
    }

    @Test
    public void shouldDelegatePermissionAndActionCheckToPermissionService() {
        // given
        when(permissionService.hasPermission(Permission.RESOURCE, READ)).thenReturn(true);
        // when
        boolean result = permissionBoundary.hasPermission(Permission.RESOURCE, READ);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE, READ);
        assertTrue(result);
    }

    @Test
    public void shouldThrowAnExceptionIfRequestedPermissionDoesNotExist() {
        assertThrows(IllegalArgumentException.class, () -> {
            permissionBoundary.hasPermissionForResourceType("NotAPermission", "CREATE", "APP");
        });
    }

    @Test
    public void shouldThrowAnExceptionIfRequestedActionDoesNotExist() {
        assertThrows(IllegalArgumentException.class, () -> {
            permissionBoundary.hasPermissionForResourceType("RESOURCE", "NADA", "APP");
        });
    }

    @Test
    public void shouldReturnFalseIfRequestedResourceTypeDoesNotExist() {
        // given // when
        boolean result = permissionBoundary.hasPermissionForResourceType("RESOURCE", "CREATE", "DAB");
        // then
        assertFalse(result);
    }

    @Test
    public void shouldInvokeResourceTypeRepository() {
        // given // when
        permissionBoundary.hasPermissionForResourceType("RESOURCE", "CREATE", "APP");
        // then
        verify(resourceTypeRepository).getByName("APP");
    }

    @Test
    public void shouldInvokePermissionServiceIfResourceTypeHasBeenFound() {
        // given
        ResourceTypeEntity resType = new ResourceTypeEntity();
        when(resourceTypeRepository.getByName("APP")).thenReturn(resType);
        when(permissionService.hasPermission(Permission.RESOURCE, CREATE, resType)).thenReturn(true);
        // when
        boolean result = permissionBoundary.hasPermissionForResourceType("RESOURCE", "CREATE", "APP");
        // then
        verify(resourceTypeRepository).getByName("APP");
        verify(permissionService).hasPermission(Permission.RESOURCE, CREATE, resType);
        assertTrue(result);
    }

    @Test
    public void shouldInvokePermissionServiceIfResourceTypeAndContextHaveBeenFound() {
        // given
        ResourceTypeEntity resType = new ResourceTypeEntity();
        ContextEntity context = new ContextEntity();
        when(resourceTypeRepository.getByName("APP")).thenReturn(resType);
        when(contextLocator.getContextById(1)).thenReturn(context);
        when(permissionService.hasPermission(Permission.RESOURCE, context, CREATE, null, resType)).thenReturn(true);
        // when
        boolean result = permissionBoundary.hasPermissionForResourceType("RESOURCE", "CREATE", "APP", 1);
        // then
        verify(resourceTypeRepository).getByName("APP");
        verify(permissionService).hasPermission(Permission.RESOURCE, context, CREATE, null, resType);
        assertTrue(result);
    }

    @Test
    public void shouldInvokePermissionServiceWithAllParams() {
        // given
        ResourceEntity resource = new ResourceEntityBuilder().build();
        ResourceGroupEntity rg = new ResourceGroupEntity();
        resource.setResourceGroup(rg);
        ResourceTypeEntity type = new ResourceTypeEntity();
        resource.setResourceType(type);
        ContextEntity context = new ContextEntity();
        when(permissionService.hasPermission(Permission.RESOURCE, context, CREATE, rg, type)).thenReturn(true);
        // when
        boolean result = permissionBoundary.hasPermission(Permission.RESOURCE, context, CREATE, resource, type);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE, context, CREATE, rg, type);
        assertTrue(result);
    }

    @Test
    public void shouldInvokePermissionServiceWithCorrectParametersOnCanCopyFromResource() {
        // given
        ResourceEntity resource = new ResourceEntityBuilder().build();
        ResourceGroupEntity rg = new ResourceGroupEntity();
        resource.setResourceGroup(rg);
        ResourceTypeEntity type = new ResourceTypeEntity();
        resource.setResourceType(type);
        when(permissionService.hasPermission(Permission.RESOURCE_RELEASE_COPY_FROM_RESOURCE, null, ALL, rg, type))
                .thenReturn(true);
        // when
        permissionBoundary.canCopyFromResource(resource);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE_RELEASE_COPY_FROM_RESOURCE, null, ALL, rg, type);
    }

    @Test
    public void shouldInvokePermissionServiceWithCorrectParametersOnCanCopyFromSpecificResourceFailureOnRead() {
        // given
        ResourceEntity resource = new ResourceEntityBuilder().build();
        ResourceGroupEntity rg = new ResourceGroupEntity();
        resource.setResourceGroup(rg);
        ResourceTypeEntity type = new ResourceTypeEntity();
        resource.setResourceType(type);
        ResourceEntity originResource = new ResourceEntityBuilder().build();
        ResourceGroupEntity org = new ResourceGroupEntity();
        originResource.setResourceGroup(org);
        originResource.setResourceType(type);
        when(permissionService.hasPermission(Permission.RESOURCE_RELEASE_COPY_FROM_RESOURCE, null, ALL, rg, type))
                .thenReturn(true);
        when(permissionService.hasPermission(Permission.RESOURCE, null, READ, org, type)).thenReturn(false);
        // when
        boolean can = permissionBoundary.canCopyFromSpecificResource(resource, org);
        verify(permissionService).hasPermission(Permission.RESOURCE_RELEASE_COPY_FROM_RESOURCE, null, ALL, rg, type);
        verify(permissionService).hasPermission(Permission.RESOURCE, null, READ, org, type);
        assertFalse(can);
    }

    @Test
    public void shouldInvokePermissionServiceWithCorrectParametersOnCanCopyFromSpecificResourceFailureOnCopyFrom() {
        // given
        ResourceEntity resource = new ResourceEntityBuilder().build();
        ResourceGroupEntity rg = new ResourceGroupEntity();
        resource.setResourceGroup(rg);
        ResourceTypeEntity type = new ResourceTypeEntity();
        resource.setResourceType(type);
        ResourceEntity originResource = new ResourceEntityBuilder().build();
        ResourceGroupEntity org = new ResourceGroupEntity();
        originResource.setResourceGroup(org);
        originResource.setResourceType(type);
        when(permissionService.hasPermission(Permission.RESOURCE_RELEASE_COPY_FROM_RESOURCE, null, ALL, rg, type))
                .thenReturn(false);
        when(permissionService.hasPermission(Permission.RESOURCE, null, READ, org, type)).thenReturn(true);
        // when
        boolean can = permissionBoundary.canCopyFromSpecificResource(resource, org);
        verify(permissionService).hasPermission(Permission.RESOURCE_RELEASE_COPY_FROM_RESOURCE, null, ALL, rg, type);
        verify(permissionService, never()).hasPermission(Permission.RESOURCE, null, READ, org, type);
        assertFalse(can);
    }

    @Test
    public void shouldInvokePermissionServiceWithCorrectParametersOnCanCopyFromSpecificResourceSuccess() {
        // given
        ResourceTypeEntity resType = new ResourceTypeEntity();
        ResourceEntity targetResource = new ResourceEntityBuilder().build();
        ResourceGroupEntity targetGroup = new ResourceGroupEntity();
        targetResource.setResourceGroup(targetGroup);
        targetResource.setResourceType(resType);

        ResourceEntity originResource = new ResourceEntityBuilder().build();
        ResourceGroupEntity originGroup = new ResourceGroupEntity();
        originResource.setResourceGroup(originGroup);
        originResource.setResourceType(resType);
        when(permissionService.hasPermission(Permission.RESOURCE_RELEASE_COPY_FROM_RESOURCE, null, ALL, targetGroup,
                resType)).thenReturn(true);
        when(permissionService.hasPermission(Permission.RESOURCE, null, READ, originGroup, resType)).thenReturn(true);
        when(permissionService.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ, originGroup, resType))
                .thenReturn(true);
        when(permissionService.hasPermission(Permission.RESOURCE_AMWFUNCTION, null, Action.READ, originGroup, resType))
                .thenReturn(true);
        when(permissionService.hasPermission(Permission.RESOURCE_PROPERTY_DECRYPT, null, Action.ALL, originGroup,
                resType)).thenReturn(true);

        // when
        boolean can = permissionBoundary.canCopyFromSpecificResource(targetResource, originGroup);

        assertTrue(can);
    }

    @Test
    public void shouldInvokeTheRightMethodOnPermissionServiceToCheckIfCanCreateResourceInstance() {
        // given
        ResourceTypeEntity resType = Mockito.mock(ResourceTypeEntity.class);
        // when
        permissionBoundary.canCreateResourceInstance(resType);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE, CREATE, resType);
    }

    @Test
    public void shouldInvokeTheRightMethodsOnPermissionServiceToCheckIfCanCreateAppAndAddToAppServer() {
        // given
        ResourceEntity resource = new ResourceEntityBuilder().build();
        ResourceTypeEntity type = new ResourceTypeEntity();
        ResourceTypeEntity asType = new ResourceTypeEntity();
        asType.setName("APPLICATIONSERVER");
        resource.setResourceType(type);
        when(permissionService.hasPermission(Permission.RESOURCE, CREATE, type)).thenReturn(true);
        when(resourceTypeProvider.getOrCreateDefaultResourceType(DefaultResourceTypeDefinition.APPLICATIONSERVER))
                .thenReturn(asType);
        // when
        permissionBoundary.canCreateAppAndAddToAppServer(resource);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE, CREATE, type);
        verify(permissionService).hasPermission(Permission.RESOURCE, UPDATE, asType);
    }

    @Test
    public void shouldObtainListOfPermissionsFromPermissionService() {
        // given // when
        permissionBoundary.getAllPermissions();
        // then
        verify(permissionService).getPermissions();
    }

    @Test
    public void shouldInvokePermissionServiceMethodsWithCorrectParametersForResourceType() {
        // given
        ResourceTypeEntity type = new ResourceTypeEntity();
        ContextEntity context = new ContextEntity();
        doReturn(type).when(entityManager).find(type.getClass(), 21);
        when(contextLocator.getContextById(23)).thenReturn(context);
        when(permissionService.hasPermission(Permission.RESOURCETYPE, context, UPDATE, null, type)).thenReturn(true);
        // when
        permissionBoundary.hasPermissionToEditPropertiesByResourceTypeAndContext(21, 23);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCETYPE, context, UPDATE, null, type);
    }

    @Test
    public void shouldInvokePermissionServiceMethodWithCorrectParametersForResource() {
        // given
        ResourceEntity resource = new ResourceEntityBuilder().build();
        ResourceGroupEntity rg = new ResourceGroupEntity();
        ResourceTypeEntity type = new ResourceTypeEntity();
        resource.setResourceGroup(rg);
        resource.setResourceType(type);
        ContextEntity context = new ContextEntity();
        doReturn(resource).when(entityManager).find(resource.getClass(), 21);
        when(contextLocator.getContextById(23)).thenReturn(context);
        when(permissionService.hasPermission(Permission.RESOURCE, context, UPDATE, rg, null)).thenReturn(false);
        // when
        permissionBoundary.hasPermissionToEditPropertiesByResourceAndContext(21, context);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE, context, UPDATE, rg, null);
    }

    @Test
    public void shouldDelegateCheckPermissionAndFireExceptionToPermissionServiceWithPermissionAndMessage() {
        // given // when
        permissionBoundary.checkPermissionAndFireException(Permission.RESOURCE, "Message");
        // then
        verify(permissionService).checkPermissionAndFireException(Permission.RESOURCE, "Message");
    }

    @Test
    public void shouldDelegateCheckPermissionAndFireExceptionToPermissionServiceWithPermissionAndActionAndMessage() {
        // given // when
        permissionBoundary.checkPermissionAndFireException(Permission.RESOURCE, Action.READ, "Message");
        // then
        verify(permissionService).checkPermissionAndFireException(Permission.RESOURCE, Action.READ, "Message");
    }

    @Test
    public void shouldDelegateHasPermissionToAddRelationToPermissionService() {
        // given
        ResourceEntity resource = new ResourceEntity();
        resource.setId(7);
        ContextEntity aContext = new ContextEntity();
        when(entityManager.find(ResourceEntity.class, 7)).thenReturn(resource);
        // when
        permissionBoundary.hasPermissionToAddRelation(resource, aContext);
        // then
        verify(permissionService).hasPermissionToAddRelation(resource, aContext);
    }

    @Test
    public void shouldInvokeTheRightMethodOfPermissionServiceToAskForResourceTemplateModifyPermission() {
        // given
        ResourceEntity resource = new ResourceEntity();
        resource.setId(12);
        when(entityManager.find(ResourceEntity.class, 12)).thenReturn(resource);
        // when
        permissionBoundary.hasPermissionToAddTemplate(resource);
        // then
        verify(permissionService, never()).hasPermissionToAddResourceTypeTemplate(any(ResourceTypeEntity.class));
        verify(permissionService).hasPermissionToAddResourceTemplate(resource);
    }

    @Test
    public void shouldInvokeTheRightMethodOfPermissionServiceToAskForResourceTypeTemplateModifyPermission() {
        // given
        ResourceTypeEntity type = new ResourceTypeEntity();
        type.setId(23);
        when(entityManager.find(ResourceTypeEntity.class, 23)).thenReturn(type);
        // when
        permissionBoundary.hasPermissionToAddTemplate(type);
        // then
        verify(permissionService, never()).hasPermissionToAddResourceTemplate(any(ResourceEntity.class));
        verify(permissionService).hasPermissionToAddResourceTypeTemplate(type);
    }

    @Test
    public void shouldInvokePermissionServiceWithRightParametersToAskForResourceTypeFunctionEditPermissionAndSkipFurtherInvocationsIfFirstOneFails() {
        // given
        ResourceTypeEntity type = new ResourceTypeEntity();
        type.setId(23);
        when(permissionBoundary.resourceTypeRepository.find(23)).thenReturn(type);
        // when
        permissionBoundary.canUpdateFunctionOfResourceOrResourceType(null, type.getId());
        // then
        verify(permissionService).hasPermission(Permission.RESOURCETYPE_AMWFUNCTION, null, UPDATE, null, type);
    }

    @Test
    public void shouldInvokePermissionServiceWithRightParametersToAskForResourceTypeFunctionEditPermission() {
        // given
        ResourceTypeEntity type = new ResourceTypeEntity();
        type.setId(23);
        when(permissionBoundary.resourceTypeRepository.find(23)).thenReturn(type);
        // when
        permissionBoundary.canUpdateFunctionOfResourceOrResourceType(null, type.getId());
        // then
        verify(permissionService).hasPermission(Permission.RESOURCETYPE_AMWFUNCTION, null, UPDATE, null, type);
    }

    @Test
    public void shouldInvokePermissionServiceWithRightParametersToAskForResourceFunctionEditPermissionAndSkipFurtherInvocationsIfFirstOneFails() {
        // given
        ResourceGroupEntity rg = new ResourceGroupEntity();
        ResourceEntity resource = new ResourceEntity();
        resource.setId(12);
        resource.setResourceGroup(rg);
        when(permissionBoundary.resourceRepository.find(12)).thenReturn(resource);
        // when
        permissionBoundary.canUpdateFunctionOfResourceOrResourceType(resource.getId(), null);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE_AMWFUNCTION, null, UPDATE, rg, null);
    }

    @Test
    public void shouldInvokePermissionServiceWithRightParametersToAskForResourceFunctionEditPermission() {
        // given
        ResourceGroupEntity rg = new ResourceGroupEntity();
        ResourceEntity resource = new ResourceEntity();
        resource.setId(12);
        resource.setResourceGroup(rg);
        when(permissionBoundary.resourceRepository.find(12)).thenReturn(resource);
        // when
        permissionBoundary.canUpdateFunctionOfResourceOrResourceType(resource.getId(), null);
        // then
        verify(permissionService).hasPermission(Permission.RESOURCE_AMWFUNCTION, null, UPDATE, rg, null);
    }

    @Test
    public void shouldDelegateGetAllUserRestrictionToPermissionService() {
        // given // when
        permissionBoundary.getAllUserRestriction();
        // then
        verify(permissionService).getAllUserRestrictions();
    }

    @Test
    public void shouldNotCreateSelfAssignedPermissionsIfCallerHasNotTheRequiredPermission() throws AMWException {
        // given
        ReleaseEntity aRelease = new ReleaseEntity();
        aRelease.setName("release");
        ResourceEntity resource = new ResourceEntityBuilder().buildResourceEntity("TestResource", null, "aType",
                aRelease, true);
        resource.getResourceGroup().setId(7);
        when(permissionService.getCurrentUserName()).thenReturn("tester");
        when(permissionService.hasPermission(Permission.ADD_ADMIN_PERMISSIONS_ON_CREATED_RESOURCE)).thenReturn(false);

        // when
        permissionBoundary.createAutoAssignedRestrictions(resource);

        // then
        verify(permissionService).hasPermission(Permission.ADD_ADMIN_PERMISSIONS_ON_CREATED_RESOURCE);
        verify(restrictionRepository, never()).create(any(RestrictionEntity.class));
    }

    @Test
    public void shouldCreateAllSelfAssignedPermissionsIfCallerHasTheRequiredPermission() throws Exception {
        // given
        ReleaseEntity aRelease = new ReleaseEntity();
        aRelease.setName("release");
        ResourceEntity resource = new ResourceEntityBuilder().buildResourceEntity("TestResource", null, "aType",
                aRelease, true);
        resource.getResourceGroup().setId(7);
        when(permissionService.getCurrentUserName()).thenReturn("tester");
        when(permissionService.hasPermission(Permission.ADD_ADMIN_PERMISSIONS_ON_CREATED_RESOURCE)).thenReturn(true);
        when(resourceGroupRepository.find(resource.getResourceGroup().getId())).thenReturn(resource.getResourceGroup());
        when(permissionRepository.getPermissionByName(anyString())).thenReturn(resourcePermission);

        // when
        permissionBoundary.createAutoAssignedRestrictions(resource);

        // then
        verify(permissionService).hasPermission(Permission.ADD_ADMIN_PERMISSIONS_ON_CREATED_RESOURCE);
        verify(restrictionRepository, times(5)).create(any(RestrictionEntity.class));
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfARoleIsGiven() throws Exception {
        // given
        String roleName1 = "Role1";
        String permissionName1 = "RESOURCE";
        String permissionName2 = "RESOURCETYPE";
        String contextNameA = "A";
        when(permissionRepository.getPermissionByName("RESOURCE")).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName("RESOURCETYPE")).thenReturn(resourceTypePermission);
        when(resourceGroupRepository.find(1)).thenReturn(new ResourceGroupEntity());

        // when
        int total = permissionBoundary.createMultipleRestrictions(roleName1, null,
                Arrays.asList(permissionName1, permissionName2), Arrays.asList(1), null, ResourceTypePermission.ANY,
                Arrays.asList(contextNameA), Arrays.asList(Action.CREATE), false, true);

        // then
        assertThat(total, is(2));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldSkipDuplicatesWithinBulkRequestAndReadExistingGrantsOnce() throws Exception {
        RoleEntity role = new RoleEntity();
        role.setName("team");
        when(permissionRepository.getRoleByName("team")).thenReturn(role);
        when(permissionRepository.getPermissionByName("RESOURCE")).thenReturn(resourcePermission);
        Mockito.doCallRealMethod().when(permissionService)
                .identicalOrMoreGeneralRestrictionExists(any(), Mockito.anyCollection());
        when(restrictionRepository.create(any())).thenAnswer(invocation -> {
            RestrictionEntity restriction = invocation.getArgument(0);
            restriction.setId(42);
            return 42;
        });

        int total = permissionBoundary.createMultipleRestrictions("team", null, List.of("RESOURCE", "RESOURCE"),
                null, null, null, null, List.of(ALL), false, false);

        assertThat(total, is(1));
        verify(permissionRepository).getRoleWithRestrictions("team");
        verify(restrictionRepository).create(any());
        verify(permissionService, never()).reloadCache();
    }

    @Test
    public void shouldSkipExistingBroaderGrantWithoutReloadingCache() throws Exception {
        RoleEntity role = new RoleEntity();
        role.setName("team");
        RestrictionEntity existing = new RestrictionEntity();
        existing.setRole(role);
        existing.setPermission(resourcePermission);
        existing.setAction(ALL);
        when(permissionRepository.getRoleByName("team")).thenReturn(role);
        when(permissionRepository.getPermissionByName("RESOURCE")).thenReturn(resourcePermission);
        when(permissionRepository.getRoleWithRestrictions("team")).thenReturn(List.of(existing));
        Mockito.doCallRealMethod().when(permissionService)
                .identicalOrMoreGeneralRestrictionExists(any(), Mockito.anyCollection());

        int total = permissionBoundary.createMultipleRestrictions("team", null, List.of("RESOURCE"),
                null, null, null, null, List.of(UPDATE), false, false);

        assertThat(total, is(0));
        verify(permissionRepository).getRoleWithRestrictions("team");
        verify(restrictionRepository, never()).create(any());
    }

    @Test
    public void shouldReadFreshGrantsOnSubsequentRequestsWithoutCacheReload() throws Exception {
        RoleEntity role = new RoleEntity();
        role.setName("team");
        RestrictionEntity existing = new RestrictionEntity();
        existing.setRole(role);
        existing.setPermission(resourcePermission);
        existing.setAction(ALL);
        when(permissionRepository.getRoleByName("team")).thenReturn(role);
        when(permissionRepository.getPermissionByName("RESOURCE")).thenReturn(resourcePermission);
        when(permissionRepository.getRoleWithRestrictions("team")).thenReturn(List.of(), List.of(existing));
        Mockito.doCallRealMethod().when(permissionService)
                .identicalOrMoreGeneralRestrictionExists(any(), Mockito.anyCollection());

        assertThat(permissionBoundary.createMultipleRestrictions("team", null, List.of("RESOURCE"),
                null, null, null, null, List.of(ALL), false, false), is(1));
        assertThat(permissionBoundary.createMultipleRestrictions("team", null, List.of("RESOURCE"),
                null, null, null, null, List.of(ALL), false, false), is(0));

        verify(permissionRepository, times(2)).getRoleWithRestrictions("team");
        verify(restrictionRepository).create(any());
        verify(permissionService, never()).reloadCache();
    }

    @Test
    public void shouldPreviewDuplicateCleanupWithoutWrites() {
        RestrictionEntity duplicate = new RestrictionEntity();
        duplicate.setId(8);
        when(restrictionRepository.findDuplicateRestrictions()).thenReturn(List.of(duplicate));

        assertThat(permissionBoundary.cleanupDuplicateRestrictions(true), is(List.of(8)));

        verify(permissionService).checkPermissionAndFireException(Permission.ASSIGN_REMOVE_PERMISSION, Action.DELETE,
                "clean up duplicate permissions");
        verify(entityManager, never()).remove(any());
        verify(entityManager, never()).flush();
        verify(permissionService, never()).reloadCache();
    }

    @Test
    public void shouldDeleteOnlySurplusRecordsAndRefreshCache() {
        RestrictionEntity duplicate = new RestrictionEntity();
        duplicate.setId(8);
        RoleEntity role = new RoleEntity();
        duplicate.setRole(role);
        role.getRestrictions().add(duplicate);
        RestrictionEntity original = new RestrictionEntity();
        original.setId(7);
        original.setRole(role);
        role.getRestrictions().add(original);
        when(restrictionRepository.findDuplicateRestrictions()).thenReturn(List.of(duplicate));

        assertThat(permissionBoundary.cleanupDuplicateRestrictions(false), is(List.of(8)));

        verify(entityManager).remove(duplicate);
        verify(entityManager).flush();
        verify(permissionService).reloadCache();
        assertThat(role.getRestrictions(), is(java.util.Set.of(original)));
    }

    @Test
    public void shouldRejectUnauthorizedCleanupBeforeReadingOrDeleting() {
        Mockito.doThrow(new ch.puzzle.itc.mobiliar.common.exception.NotAuthorizedException())
                .when(permissionService).checkPermissionAndFireException(Permission.ASSIGN_REMOVE_PERMISSION,
                        Action.DELETE, "clean up duplicate permissions");

        assertThrows(ch.puzzle.itc.mobiliar.common.exception.NotAuthorizedException.class,
                () -> permissionBoundary.cleanupDuplicateRestrictions(false));

        verify(restrictionRepository, never()).findDuplicateRestrictions();
        verify(entityManager, never()).remove(any());
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfUsersAreGiven() throws Exception {
        // given
        String userName1 = "User1";
        String userName2 = "User2";
        String permissionName1 = "RESOURCE";
        String permissionName2 = "RESOURCETYPE";
        when(permissionRepository.getPermissionByName("RESOURCE")).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName("RESOURCETYPE")).thenReturn(resourceTypePermission);
        when(resourceGroupRepository.find(1)).thenReturn(new ResourceGroupEntity());

        // when
        int total = permissionBoundary.createMultipleRestrictions(null, Arrays.asList(userName1, userName2),
                Arrays.asList(permissionName1, permissionName2), Arrays.asList(1), null, ResourceTypePermission.ANY,
                null, Arrays.asList(Action.CREATE), false, true);

        // then
        assertThat(total, is(4));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfUsersAndRoleAreGiven() throws Exception {
        // given
        String roleName1 = "Role1";
        String userName1 = "User1";
        String userName2 = "User2";
        String permissionName1 = "RESOURCE";
        String permissionName2 = "RESOURCETYPE";
        String contextNameA = "A";
        when(permissionRepository.getPermissionByName("RESOURCE")).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName("RESOURCETYPE")).thenReturn(resourceTypePermission);
        when(resourceGroupRepository.find(1)).thenReturn(new ResourceGroupEntity());

        // when
        int total = permissionBoundary.createMultipleRestrictions(roleName1, Arrays.asList(userName1, userName2),
                Arrays.asList(permissionName1, permissionName2), Arrays.asList(1), null, ResourceTypePermission.ANY,
                Arrays.asList(contextNameA), Arrays.asList(Action.CREATE), false, true);

        // then
        assertThat(total, is(6));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfUsersAndRoleAndTwoActionsAreGiven() throws Exception {
        // given
        String roleName1 = "Role1";
        String userName1 = "User1";
        String userName2 = "User2";
        when(permissionRepository.getPermissionByName(resourcePermission.getValue())).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName(resourceTypePermission.getValue()))
                .thenReturn(resourceTypePermission);
        when(resourceGroupRepository.find(1)).thenReturn(new ResourceGroupEntity());

        // when
        int total = permissionBoundary.createMultipleRestrictions(roleName1, Arrays.asList(userName1, userName2),
                Arrays.asList(resourcePermission.getValue(), resourceTypePermission.getValue()), Arrays.asList(1), null,
                ResourceTypePermission.ANY, null, Arrays.asList(Action.CREATE, Action.UPDATE), false, true);

        // then
        assertThat(total, is(12));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfUsersAndRoleAndTwoActionsAndTwoContextsAreGiven()
            throws Exception {
        // given
        String roleName1 = "Role1";
        String userName1 = "User1";
        String userName2 = "User2";
        String contextNameA = "A";
        String contextNameB = "B";
        when(permissionRepository.getPermissionByName(resourcePermission.getValue())).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName(resourceTypePermission.getValue()))
                .thenReturn(resourceTypePermission);
        when(resourceGroupRepository.find(1)).thenReturn(new ResourceGroupEntity());

        // when
        int total = permissionBoundary.createMultipleRestrictions(roleName1, Arrays.asList(userName1, userName2),
                Arrays.asList(resourcePermission.getValue(), resourceTypePermission.getValue()), Arrays.asList(1), null,
                ResourceTypePermission.ANY, Arrays.asList(contextNameA, contextNameB),
                Arrays.asList(Action.CREATE, Action.UPDATE), false, true);

        // then
        assertThat(total, is(24));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfUsersAndRoleAndTwoActionsAndTwoContextsAndTwoResourceGroupsAreGiven()
            throws Exception {
        // given
        String roleName1 = "Role1";
        String userName1 = "User1";
        String userName2 = "User2";
        String contextNameA = "A";
        String contextNameB = "B";
        when(permissionRepository.getPermissionByName(resourcePermission.getValue())).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName(resourceTypePermission.getValue()))
                .thenReturn(resourceTypePermission);
        when(resourceGroupRepository.find(anyInt())).thenReturn(new ResourceGroupEntity());

        // when
        int total = permissionBoundary.createMultipleRestrictions(roleName1, Arrays.asList(userName1, userName2),
                Arrays.asList(resourcePermission.getValue(), resourceTypePermission.getValue()), Arrays.asList(1, 2),
                null, ResourceTypePermission.ANY, Arrays.asList(contextNameA, contextNameB),
                Arrays.asList(Action.CREATE, Action.UPDATE), false, true);

        // then
        assertThat(total, is(48));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfUsersAndRoleAndTwoActionsAndTwoContextsAndTwoResourceTypesAreGiven()
            throws Exception {
        // given
        String roleName1 = "Role1";
        String userName1 = "User1";
        String userName2 = "User2";
        String resourceTypeName1 = "APPLICATION";
        String resourceTypeName2 = "APPSERVER";
        String contextNameA = "A";
        String contextNameB = "B";
        when(permissionRepository.getPermissionByName(resourcePermission.getValue())).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName(resourceTypePermission.getValue()))
                .thenReturn(resourceTypePermission);
        when(resourceTypeRepository.getByName(anyString())).thenReturn(new ResourceTypeEntity());

        // when
        int total = permissionBoundary.createMultipleRestrictions(roleName1, Arrays.asList(userName1, userName2),
                Arrays.asList(resourcePermission.getValue(), resourceTypePermission.getValue()), null,
                Arrays.asList(resourceTypeName1, resourceTypeName2), ResourceTypePermission.ANY,
                Arrays.asList(contextNameA, contextNameB), Arrays.asList(Action.CREATE, Action.UPDATE), false, true);

        // then
        assertThat(total, is(48));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfUsersAndRoleAndTwoActionsAndTwoResourceTypesAreGiven()
            throws Exception {
        // given
        String roleName1 = "Role1";
        String userName1 = "User1";
        String userName2 = "User2";
        String resourceTypeName1 = "APPLICATION";
        String resourceTypeName2 = "APPSERVER";
        when(permissionRepository.getPermissionByName(resourcePermission.getValue())).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName(resourceTypePermission.getValue()))
                .thenReturn(resourceTypePermission);
        when(resourceTypeRepository.getByName(anyString())).thenReturn(new ResourceTypeEntity());

        // when
        int total = permissionBoundary.createMultipleRestrictions(roleName1, Arrays.asList(userName1, userName2),
                Arrays.asList(resourcePermission.getValue(), resourceTypePermission.getValue()), null,
                Arrays.asList(resourceTypeName1, resourceTypeName2), ResourceTypePermission.ANY, null,
                Arrays.asList(Action.CREATE, Action.UPDATE), false, true);

        // then
        assertThat(total, is(24));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfUsersAndRoleAndTwoActionsAndTwoContextsAreButNoResourceGroupsOrResourceTypesAreGiven()
            throws Exception {
        // given
        String roleName1 = "Role1";
        String userName1 = "User1";
        String userName2 = "User2";
        String contextNameA = "A";
        String contextNameB = "B";
        when(permissionRepository.getPermissionByName(resourcePermission.getValue())).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName(resourceTypePermission.getValue()))
                .thenReturn(resourceTypePermission);

        // when
        int total = permissionBoundary.createMultipleRestrictions(roleName1, Arrays.asList(userName1, userName2),
                Arrays.asList(resourcePermission.getValue(), resourceTypePermission.getValue()), null, null,
                ResourceTypePermission.ANY, Arrays.asList(contextNameA, contextNameB),
                Arrays.asList(Action.CREATE, Action.UPDATE), false, true);

        // then
        assertThat(total, is(24));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService).reloadCache();
    }

    @Test
    public void shouldCreateTheRightAmountOfRestrictionsIfUsersAndRoleAndTwoActionsAreButNoResourceGroupsOrResourceTypesAreGiven()
            throws Exception {
        // given
        String roleName1 = "Role1";
        String userName1 = "User1";
        String userName2 = "User2";
        when(permissionRepository.getPermissionByName(resourcePermission.getValue())).thenReturn(resourcePermission);
        when(permissionRepository.getPermissionByName(resourceTypePermission.getValue()))
                .thenReturn(resourceTypePermission);

        // when
        int total = permissionBoundary.createMultipleRestrictions(roleName1, Arrays.asList(userName1, userName2),
                Arrays.asList(resourcePermission.getValue(), resourceTypePermission.getValue()), null, null,
                ResourceTypePermission.ANY, null, Arrays.asList(Action.CREATE, Action.UPDATE), false, false);

        // then
        assertThat(total, is(12));
        verify(restrictionRepository, times(total)).create(any(RestrictionEntity.class));
        verify(permissionService, times(0)).reloadCache();
    }

    @Test
    public void shouldThrowAnExceptionIfBothResourceTypeAndResourceGroupAreGiven() throws Exception {
        // given
        String roleName1 = "Role1";
        String resourceTypeName1 = "APPLICATION";
        when(permissionRepository.getPermissionByName(resourcePermission.getValue()))
                .thenReturn(resourcePermission);
        when(resourceTypeRepository.getByName(anyString())).thenReturn(new ResourceTypeEntity());

        // when // then
        assertThrows(AMWException.class, () -> {
            permissionBoundary.createMultipleRestrictions(roleName1, null, Arrays.asList(resourcePermission.getValue()),
                    Arrays.asList(1), Arrays.asList(resourceTypeName1), ResourceTypePermission.ANY, null,
                    Arrays.asList(Action.CREATE, Action.UPDATE), false, true);
        });
        verify(permissionService, times(0)).reloadCache();
    }

    @Test
    public void canModifyTemplateOfResourceTypeShouldCheckResourceTypeTemplatePermission() {
        ResourceTypeEntity type = new ResourceTypeEntity();
        Mockito.when(resourceTypeRepository.find(3)).thenReturn(type);
        Mockito.when(permissionService.hasPermission(Permission.RESOURCETYPE_TEMPLATE, null, Action.UPDATE, null, type)).thenReturn(true);

        org.junit.jupiter.api.Assertions.assertTrue(permissionBoundary.canModifyTemplateOfResourceOrResourceType(null, 3, Action.UPDATE));
        Mockito.verify(permissionService, Mockito.never()).hasPermission(Mockito.eq(Permission.RESOURCE_TEMPLATE), Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
    }
}
