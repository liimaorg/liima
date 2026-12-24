package ch.puzzle.itc.mobiliar.business.resourcerelation.control;

import ch.puzzle.itc.mobiliar.business.resourcegroup.boundary.ResourceLocator;
import ch.puzzle.itc.mobiliar.business.resourcegroup.control.ResourceGroupPersistenceService;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.Application;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceGroupEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.boundary.AddApplicationCommand;
import ch.puzzle.itc.mobiliar.business.resourcerelation.boundary.ListApplicationsForAppServerUseCase;
import ch.puzzle.itc.mobiliar.business.resourcerelation.boundary.RelationEditor;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ConsumedResourceRelationEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeEntity;
import ch.puzzle.itc.mobiliar.common.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.persistence.EntityManager;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ApplicationServerRelationServiceTest {

    private static final int APP_SERVER_ID = 1;

    @Mock
    ResourceLocator resourceLocator;
    @Mock
    ResourceGroupPersistenceService resourceGroupPersistenceService;
    @Mock
    RelationEditor relationEditor;
    @Mock
    ListApplicationsForAppServerUseCase listApplicationsUseCase;
    @Mock
    EntityManager entityManager;

    @InjectMocks
    ApplicationServerRelationService service;
    @InjectMocks
    ApplicationServerRelationAdditionService additionService;

    ResourceEntity appServer;

    @BeforeEach
    void setUp() {
        ResourceTypeEntity type = mock(ResourceTypeEntity.class);
        when(type.isApplicationServerResourceType()).thenReturn(true);
        appServer = mock(ResourceEntity.class);
        when(appServer.getResourceType()).thenReturn(type);
        when(resourceLocator.getResourceWithGroupAndRelatedResources(APP_SERVER_ID)).thenReturn(appServer);
    }

    private ResourceGroupEntity group(int id) {
        ResourceGroupEntity group = mock(ResourceGroupEntity.class);
        org.mockito.Mockito.lenient().when(group.getId()).thenReturn(id);
        return group;
    }

    @Test
    void listAvailableApplicationsShouldExcludeAlreadyAssignedGroups() throws Exception {
        ResourceGroupEntity unassigned = group(10);
        ResourceGroupEntity alreadyOnServer = group(20);
        ResourceGroupEntity fromOtherRelease = group(30);

        ResourceEntity unassignedResource = mock(ResourceEntity.class);
        when(unassignedResource.getResourceGroup()).thenReturn(unassigned);
        Application application = mock(Application.class);
        when(application.getEntity()).thenReturn(unassignedResource);
        when(resourceGroupPersistenceService.getAllApplicationsNotBelongingToAServer())
                .thenReturn(Collections.singletonList(application));

        ResourceEntity slave = mock(ResourceEntity.class);
        when(slave.getResourceGroup()).thenReturn(alreadyOnServer);
        ConsumedResourceRelationEntity relation = mock(ConsumedResourceRelationEntity.class);
        when(relation.getSlaveResource()).thenReturn(slave);
        when(appServer.getConsumedMasterRelations()).thenReturn(Set.of(relation));
        when(relationEditor.getApplicationsFromOtherResourcesInGroup(appServer))
                .thenReturn(Set.of(alreadyOnServer, fromOtherRelease));

        List<ResourceGroupEntity> result = service.listAvailableApplications(APP_SERVER_ID);

        assertEquals(2, result.size());
        assertEquals(Set.of(10, 30), Set.of(result.get(0).getId(), result.get(1).getId()));
    }

    @Test
    void addApplicationShouldRejectApplicationNotAvailable() throws Exception {
        ResourceGroupEntity group = group(20);
        when(entityManager.find(ResourceGroupEntity.class, 20)).thenReturn(group);
        ResourceTypeEntity appType = mock(ResourceTypeEntity.class);
        when(appType.getName()).thenReturn("APPLICATION");
        when(group.getResourceType()).thenReturn(appType);
        when(listApplicationsUseCase.listAvailableApplications(APP_SERVER_ID)).thenReturn(Collections.emptyList());

        assertThrows(ValidationException.class,
                () -> additionService.addApplication(new AddApplicationCommand(APP_SERVER_ID, 20)));
        verify(relationEditor, never()).addRelation(any(), any(), org.mockito.ArgumentMatchers.anyBoolean(), any());
    }

    @Test
    void addApplicationShouldAddAvailableApplication() throws Exception {
        ResourceGroupEntity group = group(10);
        when(entityManager.find(ResourceGroupEntity.class, 10)).thenReturn(group);
        ResourceTypeEntity appType = mock(ResourceTypeEntity.class);
        when(appType.getName()).thenReturn("APPLICATION");
        when(group.getResourceType()).thenReturn(appType);
        when(listApplicationsUseCase.listAvailableApplications(APP_SERVER_ID))
                .thenReturn(Collections.singletonList(group));

        additionService.addApplication(new AddApplicationCommand(APP_SERVER_ID, 10));

        verify(relationEditor).addRelation(APP_SERVER_ID, 10, false, null);
    }
}
