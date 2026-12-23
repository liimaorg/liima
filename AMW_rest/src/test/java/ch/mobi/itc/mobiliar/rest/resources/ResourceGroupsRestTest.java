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

package ch.mobi.itc.mobiliar.rest.resources;

import ch.mobi.itc.mobiliar.rest.dtos.ResourceGroupDTO;
import ch.mobi.itc.mobiliar.rest.dtos.ResourceDTO;
import ch.mobi.itc.mobiliar.rest.dtos.ReleaseDTO;
import ch.mobi.itc.mobiliar.rest.dtos.ResourceReleaseCopyDTO;
import ch.mobi.itc.mobiliar.rest.dtos.ResourceReleaseDTO;
import ch.mobi.itc.mobiliar.rest.exceptions.ExceptionDto;
import ch.puzzle.itc.mobiliar.business.deploy.boundary.DeploymentBoundary;
import ch.puzzle.itc.mobiliar.business.environment.entity.ContextEntity;
import ch.puzzle.itc.mobiliar.business.releasing.boundary.ReleaseLocator;
import ch.puzzle.itc.mobiliar.business.releasing.entity.ReleaseEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.boundary.CopyResource;
import ch.puzzle.itc.mobiliar.business.resourcegroup.boundary.ResourceBoundary;
import ch.puzzle.itc.mobiliar.business.resourcegroup.boundary.ResourceGroupLocator;
import ch.puzzle.itc.mobiliar.business.resourcegroup.boundary.ResourceLocator;
import ch.puzzle.itc.mobiliar.business.resourcegroup.control.CopyResourceResult;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.Resource;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceGroupEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeEntity;
import ch.puzzle.itc.mobiliar.business.server.boundary.ServerView;
import ch.puzzle.itc.mobiliar.common.exception.AMWException;
import ch.puzzle.itc.mobiliar.common.exception.ElementAlreadyExistsException;
import ch.puzzle.itc.mobiliar.common.exception.NotFoundException;
import ch.puzzle.itc.mobiliar.common.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.ws.rs.core.Response;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static ch.puzzle.itc.mobiliar.common.util.ApplicationServerContainer.APPSERVERCONTAINER;
import static javax.ws.rs.core.Response.Status.*;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ResourceGroupsRestTest {

    @InjectMocks
    ResourceGroupsRest rest;

    @Mock
    ResourceGroupLocator resourceGroupLocatorMock;

    @Mock
    ResourceLocator resourceLocatorMock;

    @Mock
    ResourceBoundary resourceBoundaryMock;

    @Mock
    CopyResource copyResourceMock;

    @Mock
    ServerView serverViewMock;

    @Mock
    ResourceRelationsRest resourceRelationsMock;

    @Mock
    ResourcePropertiesRest resourcePropertiesMock;

    @Mock
    ResourceTemplatesRest resourceTemplatesRestMock;

    @Mock
    ReleaseLocator releaseLocatorMock;

    @Mock
    DeploymentBoundary deploymentBoundaryMock;

    @Test
    public void getByIdShouldIncludeApplicationServerPermissionScope() throws NotFoundException {
        ResourceEntity application = createResourceEntity(251811, 250911, "liima", "APPLICATION");
        ResourceEntity server = createResourceEntity(251810, 250910, "liima-app-server", "APPLICATIONSERVER");
        when(resourceBoundaryMock.getResource(application.getId())).thenReturn(application);
        when(resourceLocatorMock.getApplicationServerForApplication(application)).thenReturn(server);

        ResourceDTO result = (ResourceDTO) rest.getById(application.getId()).getEntity();

        assertEquals(application.getResourceGroup().getId(), result.getResourceGroupId());
        assertEquals(server.getId(), result.getApplicationServerId());
        assertEquals(server.getName(), result.getApplicationServerName());
        assertEquals(server.getResourceGroup().getId(), result.getApplicationServerResourceGroupId());
        verify(resourceLocatorMock).getApplicationServerForApplication(application);
        verifyNoMoreInteractions(resourceLocatorMock);
    }

    @Test
    public void getByIdShouldOmitApplicationServerScopeWhenThereIsNoServer() throws NotFoundException {
        ResourceEntity application = createResourceEntity(251811, 250911, "liima", "APPLICATION");
        when(resourceBoundaryMock.getResource(application.getId())).thenReturn(application);

        ResourceDTO result = (ResourceDTO) rest.getById(application.getId()).getEntity();

        assertFalse(result.isHasApplicationServer());
        assertNull(result.getApplicationServerResourceGroupId());
    }

    @Test
    public void getByIdShouldNotExposeApplicationServerScopeForContainer() throws NotFoundException {
        ResourceEntity application = createResourceEntity(251811, 250911, "liima", "APPLICATION");
        ResourceEntity container = createResourceEntity(1, 2, APPSERVERCONTAINER.getDisplayName(), "APPLICATIONSERVER");
        when(resourceBoundaryMock.getResource(application.getId())).thenReturn(application);
        when(resourceLocatorMock.getApplicationServerForApplication(application)).thenReturn(container);

        ResourceDTO result = (ResourceDTO) rest.getById(application.getId()).getEntity();

        assertTrue(result.isHasApplicationServer());
        assertNull(result.getApplicationServerId());
        assertNull(result.getApplicationServerResourceGroupId());
    }

    @Test
    public void getResourcesWhenTypeIsNullAndNoRessourceGroupsShouldReturnEmptyResult() {
        // given
        String typeName = null;
        List<ResourceGroupEntity> resourceGroupEntities = new ArrayList<>();

        when(resourceGroupLocatorMock.getResourceGroups()).thenReturn(resourceGroupEntities);

        // when
        List<ResourceGroupDTO> resourcesResult = rest.getResources(typeName, null);

        // then
        assertTrue(resourcesResult.isEmpty());
    }

    @Test
    public void getReleasesForResourceIncludesInstallationDate() {
        ReleaseEntity release = new ReleaseEntity();
        release.setId(22);
        release.setName("RL-25.10");
        Date installationDate = new Date(1750000000000L);
        release.setInstallationInProductionAt(installationDate);

        ResourceEntity resource = mock(ResourceEntity.class);
        when(resource.getId()).thenReturn(11);
        when(resource.getRelease()).thenReturn(release);

        ResourceGroupEntity group = createResourceGroupEntity("group", "APPLICATION");
        group.setId(7);
        group.setResources(Set.of(resource));
        when(resource.getResourceGroup()).thenReturn(group);
        when(resourceLocatorMock.getResourceById(42)).thenReturn(resource);
        when(resourceGroupLocatorMock.getResourceGroupById(7)).thenReturn(group);

        Response response = rest.getReleasesForResource(42);

        List<ReleaseDTO> releases = (List<ReleaseDTO>) response.getEntity();
        assertEquals(1, releases.size());
        assertEquals(installationDate, releases.get(0).getInstallationInProductionAt());
    }

    @Test
    public void getResourcesWhenTypeIsNullShouldReturnAllGroups() {
        // given
        String typeName = null;
        List<ResourceGroupEntity> resourceGroupEntities = new ArrayList<>();
        resourceGroupEntities.add(createResourceGroupEntity("name", "type"));
        resourceGroupEntities.add(createResourceGroupEntity("name2", "type2"));

        when(resourceGroupLocatorMock.getResourceGroups()).thenReturn(resourceGroupEntities);

        // when
        List<ResourceGroupDTO> resourcesResult = rest.getResources(typeName, null);

        // then
        assertFalse(resourcesResult.isEmpty());
        assertEquals(resourceGroupEntities.size(), resourcesResult.size());
    }

    @Test
    public void getResourcesWhenTypeIsNullAndFoundResourceGroupTypeIsNullShouldReturnTheGroup() {
        // given
        String typeName = null;
        List<ResourceGroupEntity> resourceGroupEntities = new ArrayList<>();
        String groupName = "name";
        resourceGroupEntities.add(createResourceGroupEntity(groupName, null));

        when(resourceGroupLocatorMock.getResourceGroups()).thenReturn(resourceGroupEntities);

        // when
        List<ResourceGroupDTO> resourcesResult = rest.getResources(typeName, null);

        // then
        assertFalse(resourcesResult.isEmpty());
        assertEquals(resourceGroupEntities.get(0).getName(), resourcesResult.get(0).getName());
        assertEquals(groupName, resourcesResult.get(0).getName());
        assertNull(resourcesResult.get(0).getType());
    }

    @Test
    public void getResourcesForTypeWhereTypeDoesNotExistsShouldReturnEmptyResult() {
        // given
        String typeName = "type";

        when(resourceGroupLocatorMock.getGroupsForType(typeName, true, true)).thenReturn(new ArrayList<ResourceGroupEntity>());

        // when
        List<ResourceGroupDTO> resourcesResult = rest.getResources(typeName, null);

        // then
        assertTrue(resourcesResult.isEmpty());
    }

    private ResourceGroupEntity createResourceGroupEntity(String name, String type) {
        ResourceGroupEntity resourceGroupEntity = new ResourceGroupEntity();
        resourceGroupEntity.setName(name);
        if (type != null) {
            ResourceTypeEntity resourceType = new ResourceTypeEntity();
            resourceType.setName(type);
            resourceGroupEntity.setResourceType(resourceType);
        }
        return resourceGroupEntity;
    }

    private ResourceEntity createResourceEntity(Integer id, Integer groupId, String name, String type) {
        ResourceGroupEntity group = createResourceGroupEntity(name, type);
        group.setId(groupId);
        ResourceEntity resource = new ResourceEntity();
        resource.setId(id);
        resource.setResourceGroup(group);
        resource.setName(name);
        resource.setResourceType(group.getResourceType());
        ReleaseEntity release = new ReleaseEntity();
        release.setName("RL-25.10");
        resource.setRelease(release);
        return resource;
    }

    @Test
    public void shouldNotAllowCreationOfNewResourcesWithoutRelease() {
        // given
        ResourceReleaseDTO resourceReleaseDTO = new ResourceReleaseDTO();
        resourceReleaseDTO.setName("Test");

        // when
        Throwable exception = assertThrows(ValidationException.class, () -> {
            rest.addResource(resourceReleaseDTO);
        });

        // then
        assertEquals(exception.getMessage(), "Release name must not be null or blank");

    }

    @Test
    public void shouldReturnExpectedLocationHeaderOnSuccessfullResourceCreation() throws AMWException {
        // given
        ResourceTypeEntity resType = new ResourceTypeEntity();
        resType.setName("APP");
        ResourceGroupEntity resGroup = new ResourceGroupEntity();
        resGroup.setName("Test");
        resGroup.setResourceType(resType);
        ReleaseEntity release = new ReleaseEntity();
        release.setName("TestRelease");
        release.setId(1);

        ResourceReleaseDTO resourceReleaseDTO = new ResourceReleaseDTO();
        resourceReleaseDTO.setName(resGroup.getName());
        resourceReleaseDTO.setType(resType.getName());
        resourceReleaseDTO.setReleaseName(release.getName());

        ResourceEntity  resEnt = new ResourceEntity();
        resEnt.setResourceGroup(resGroup);
        resEnt.setName(resGroup.getName());
        Resource resource = Resource.createByResource(resEnt, resType, new ContextEntity());
        Mockito.when(resourceBoundaryMock.createNewResourceByName(resGroup.getName(), resType.getName(), release.getName())).thenReturn(resource);

        // when
        Response response = rest.addResource(resourceReleaseDTO);

        // then
        assertEquals(OK.getStatusCode(), response.getStatus());
    }

    @Test
    public void shouldNotAllowCreationOfResourceReleaseOfAResourcesWithEmptyName() {
        // given
        ResourceReleaseCopyDTO resourceReleaseCopyDTO = new ResourceReleaseCopyDTO();
        resourceReleaseCopyDTO.setReleaseName("");
        resourceReleaseCopyDTO.setSourceReleaseName("TestRelease");

        // when
        Response response = rest.addNewResourceRelease(resourceReleaseCopyDTO, "TestResourceGroup");

        // then
        assertEquals(BAD_REQUEST.getStatusCode(), response.getStatus());

    }

    @Test
    public void shouldNotAllowCreationOfResourceReleaseOfAResourcesWithoutOriginRelease() {
        // given
        ResourceReleaseCopyDTO resourceReleaseCopyDTO = new ResourceReleaseCopyDTO();
        resourceReleaseCopyDTO.setReleaseName("NewRelease");
        resourceReleaseCopyDTO.setSourceReleaseName("");

        // when
        Response response = rest.addNewResourceRelease(resourceReleaseCopyDTO, "TestResourceGroup");

        // then
        assertEquals(BAD_REQUEST.getStatusCode(), response.getStatus());

    }

    @Test
    public void shouldReturnExpectedLocationHeaderOnSuccessfullResourceReleaseCreation() throws AMWException {
        // given
        ResourceReleaseCopyDTO resourceReleaseCopyDTO = new ResourceReleaseCopyDTO();
        resourceReleaseCopyDTO.setReleaseName("NewRelease");
        resourceReleaseCopyDTO.setSourceReleaseName("TestRelease");
        String resourceGroupName = "TestApp";

        CopyResourceResult copyResourceResult = new CopyResourceResult(resourceGroupName);
        Mockito.when(copyResourceMock.doCreateResourceRelease(resourceGroupName, resourceReleaseCopyDTO.getReleaseName(),
                resourceReleaseCopyDTO.getSourceReleaseName())).thenReturn(copyResourceResult);

        // when
        Response response = rest.addNewResourceRelease(resourceReleaseCopyDTO, resourceGroupName);

        // then
        assertEquals(CREATED.getStatusCode(), response.getStatus());
        assertTrue(response.getMetadata().get("Location").contains("/resources/" + resourceGroupName + "/" + resourceReleaseCopyDTO.getReleaseName()));
    }

    @Test
    public void shouldReturnBadRequestIfReleaseCreationFailed() throws AMWException {
        // given
        ResourceReleaseCopyDTO resourceReleaseCopyDTO = new ResourceReleaseCopyDTO();
        resourceReleaseCopyDTO.setReleaseName("NewRelease");
        resourceReleaseCopyDTO.setSourceReleaseName("TestRelease");
        String resourceGroupName = "TetApp";

        CopyResourceResult copyResourceResult = new CopyResourceResult(resourceGroupName);
        copyResourceResult.getExceptions().add("bogus");
        Mockito.when(copyResourceMock.doCreateResourceRelease(resourceGroupName, resourceReleaseCopyDTO.getReleaseName(),
                resourceReleaseCopyDTO.getSourceReleaseName())).thenReturn(copyResourceResult);

        // when
        Response response = rest.addNewResourceRelease(resourceReleaseCopyDTO, resourceGroupName);

        // then
        assertEquals(BAD_REQUEST.getStatusCode(), response.getStatus());
    }

    @Test
    public void shouldInvokeResourcesWithRightArgumentsOnGetClosestPastRelease() throws ValidationException, NotFoundException {
        // given
        String resourceGroupName = "TEST";
        String releaseName = "RL-17.10";
        String env = "V";
        String resourceTypeName = "APPLICATION";
        ReleaseEntity closestRelease = new ReleaseEntity();
        closestRelease.setName("RL-16.10");
        when(resourceLocatorMock.getExactOrClosestPastReleaseByGroupNameAndRelease(resourceGroupName,releaseName)).thenReturn(closestRelease);

        // when
        rest.getExactOrClosestPastRelease(resourceGroupName, releaseName, env, resourceTypeName);

        // then
        verify(resourceRelationsMock).getResourceRelations(resourceGroupName, closestRelease.getName(), resourceTypeName);
        verify(resourcePropertiesMock).getPropertiesByResourceGroupNameAndReleaseName(resourceGroupName, closestRelease.getName(), env);
        verify(resourceTemplatesRestMock).getResourceTemplates(resourceGroupName, closestRelease.getName());
    }

    @Test
    public void shouldInvokeBoundaryWithRightArgumentsOnGetApplicationsWithVersionForRelease() throws NotFoundException {
        // given
        Integer resourceGroupId = 8;
        Integer releaseId = 9;
        ResourceEntity appServer = new ResourceEntity();
        List<Integer> contextIds = Arrays.asList(1,2);
        ReleaseEntity release = new ReleaseEntity();
        release.setName("TestRelease");
        when(resourceLocatorMock.getExactOrClosestPastReleaseByGroupIdAndReleaseId(resourceGroupId, releaseId)).thenReturn(appServer);
        when(releaseLocatorMock.getReleaseById(releaseId)).thenReturn(release);

        // when
        rest.getApplicationsWithVersionForRelease(resourceGroupId, releaseId, contextIds);

        // then
        verify(deploymentBoundaryMock, times(1)).getVersions(appServer, contextIds, release);
    }

    @Test
    public void shouldReturnBadRequestWhenCopyFromDoesNotSucceed() throws ValidationException, AMWException {
        // given
        CopyResourceResult copyResourceResult = mock(CopyResourceResult.class);
        when(copyResourceResult.isSuccess()).thenReturn(false);
        when(copyResourceMock.doCopyResource("targetResourceGroupName", "targetReleaseName", "originResourceGroupName", "originReleaseName")).thenReturn(copyResourceResult);

        // when
        final Response response = rest.copyFromResource("targetResourceGroupName", "targetReleaseName", "originResourceGroupName", "originReleaseName");

        // then
        assertThat(response.getStatus(), is(BAD_REQUEST.getStatusCode()));
        assertThat(((ExceptionDto) response.getEntity()).getMessage(), is("Copy from Origin failed"));
    }

    @Test
    public void shouldReturnBadRequestWhenResourcesOfDifferentTypes() throws ValidationException, AMWException {
        when(copyResourceMock.doCopyResource("targetResourceGroupName", "targetReleaseName", "originResourceGroupName", "originReleaseName")).thenThrow(new AMWException("Target and origin Resource are not of the same ResourceType"));

        // when
        Response response = rest.copyFromResource("targetResourceGroupName", "targetReleaseName", "originResourceGroupName", "originReleaseName");

        // then
        assertEquals(BAD_REQUEST.getStatusCode(), response.getStatus());
    }

    @Test
    public void shouldAllowCopy() throws ValidationException, AMWException {
        // given
        CopyResourceResult copyResourceResult = mock(CopyResourceResult.class);
        when(copyResourceResult.isSuccess()).thenReturn(true);
        when(copyResourceMock.doCopyResource("targetResourceGroupName", "targetReleaseName", "originResourceGroupName", "originReleaseName")).thenReturn(copyResourceResult);

        // when
        Response response = rest.copyFromResource("targetResourceGroupName", "targetReleaseName", "originResourceGroupName", "originReleaseName");

        // then
        assertEquals(OK.getStatusCode(), response.getStatus());
    }

    @Test
    public void shouldFilterOutAppServerContainer() {
        // given
        ResourceGroupEntity wanted = new ResourceGroupEntity();
        wanted.setId(7);
        wanted.setName("wanted");
        ResourceGroupEntity unWanted = new ResourceGroupEntity();
        unWanted.setId(8);
        unWanted.setName(APPSERVERCONTAINER.getDisplayName());
        when(resourceGroupLocatorMock.getAllResourceGroupsByName()).thenReturn(Arrays.asList(wanted, unWanted));

        // when
        List<ResourceGroupDTO> filteredGroups = rest.getAllResourceGroups(false);

        // then
        assertThat(filteredGroups.size(), is(1));
        assertThat(filteredGroups.get(0).getName(), is(wanted.getName()));
    }

    @Test
    public void shouldDeleteResource() throws NotFoundException, ElementAlreadyExistsException {
        // given
        Integer resourceGroupId = 8;
        Integer resourceId = 9;
        Integer releaseId = 10;
        ResourceEntity resource = new ResourceEntity();
        resource.setId(resourceId);
        when(resourceLocatorMock.getResourceByGroupIdAndRelease(resourceGroupId, releaseId)).thenReturn(resource);

        // when
        rest.deleteResourceRelease(resourceGroupId, releaseId);

        // then
        verify(resourceBoundaryMock, times(1)).removeResource(resourceId);
    }

    @Test
    public void shouldReturnNotFoundWhenDeleteResource() throws NotFoundException, ElementAlreadyExistsException {
        // given
        Integer resourceGroupId = 8;
        Integer releaseId = 10;
        when(resourceLocatorMock.getResourceByGroupIdAndRelease(resourceGroupId, releaseId)).thenReturn(null);

        // when
        final Response response = rest.deleteResourceRelease(resourceGroupId, releaseId);

        // then
        assertThat(response.getStatus(), is(NOT_FOUND.getStatusCode()));
        assertThat(((ExceptionDto) response.getEntity()).getMessage(), is("Resource not found"));
    }



}
