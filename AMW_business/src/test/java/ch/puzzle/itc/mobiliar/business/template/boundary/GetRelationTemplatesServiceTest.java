package ch.puzzle.itc.mobiliar.business.template.boundary;

import ch.puzzle.itc.mobiliar.business.property.entity.ResourceEditRelation;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.boundary.ResourceRelationMapper;
import ch.puzzle.itc.mobiliar.business.resourcerelation.control.ResourceRelationService;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.AbstractResourceRelationEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ConsumedResourceRelationEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ProvidedResourceRelationEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ResourceRelationTypeEntity;
import ch.puzzle.itc.mobiliar.business.security.boundary.PermissionBoundary;
import ch.puzzle.itc.mobiliar.business.security.entity.Action;
import ch.puzzle.itc.mobiliar.business.security.entity.Permission;
import ch.puzzle.itc.mobiliar.business.template.control.TemplatesScreenDomainService;
import ch.puzzle.itc.mobiliar.business.template.entity.TemplateDescriptorEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.persistence.EntityManager;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetRelationTemplatesServiceTest {

    @InjectMocks
    GetRelationTemplatesService service;

    @Mock
    ResourceRelationMapper resourceRelationMapper;

    @Mock
    ResourceRelationService resourceRelationService;

    @Mock
    TemplatesScreenDomainService templateService;

    @Mock
    PermissionBoundary permissionBoundary;

    @Mock
    EntityManager entityManager;

    @Mock
    ResourceEditRelation relation;

    ResourceTypeEntity masterType;

    @BeforeEach
    void setUp() throws Exception {
        when(resourceRelationMapper.toResourceEditRelation(7)).thenReturn(relation);
        when(relation.getResRelId()).thenReturn(7);
        when(relation.getResRelTypeId()).thenReturn(8);
        masterType = new ResourceTypeEntity();
        ResourceRelationTypeEntity relationType = new ResourceRelationTypeEntity();
        relationType.setResourceTypes(masterType, new ResourceTypeEntity());
        when(entityManager.find(ResourceRelationTypeEntity.class, 8)).thenReturn(relationType);
        when(permissionBoundary.hasPermission(Permission.RESOURCETYPE_TEMPLATE, null, Action.READ, null, masterType))
                .thenReturn(true);
    }

    static Stream<AbstractResourceRelationEntity> relationKinds() {
        return Stream.of(new ConsumedResourceRelationEntity(), new ProvidedResourceRelationEntity());
    }

    @ParameterizedTest
    @MethodSource("relationKinds")
    void shouldLoadConcreteRelationAndInheritedTemplates(AbstractResourceRelationEntity entity) throws Exception {
        ResourceEntity master = new ResourceEntity();
        entity.setMasterResource(master);
        when(resourceRelationService.getResourceRelation(7)).thenReturn(entity);
        when(permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ, master, null))
                .thenReturn(true);
        TemplateDescriptorEntity ownTemplate = new TemplateDescriptorEntity();
        TemplateDescriptorEntity inheritedTemplate = new TemplateDescriptorEntity();
        when(templateService.getGlobalTemplatesForResourceRelation(relation)).thenReturn(List.of(ownTemplate));
        when(templateService.getGlobalTemplatesForResourceRelationType(relation)).thenReturn(List.of(inheritedTemplate));

        List<TemplateDescriptorEntity> result = service.getTemplatesForResourceRelation(7);

        assertEquals(List.of(ownTemplate, inheritedTemplate), result);
        assertEquals(TemplateDescriptorEntity.TemplateSourceType.RESOURCE_RELATION, ownTemplate.getSourceType());
        assertEquals(TemplateDescriptorEntity.TemplateSourceType.RESOURCE_TYPE_RELATION, inheritedTemplate.getSourceType());
    }

    @ParameterizedTest
    @MethodSource("relationKinds")
    void shouldKeepResourceAndTypeReadPermissionsSeparate(AbstractResourceRelationEntity entity) throws Exception {
        ResourceEntity master = new ResourceEntity();
        entity.setMasterResource(master);
        when(resourceRelationService.getResourceRelation(7)).thenReturn(entity);
        when(permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ, master, null))
                .thenReturn(false);
        TemplateDescriptorEntity inheritedTemplate = new TemplateDescriptorEntity();
        when(templateService.getGlobalTemplatesForResourceRelationType(relation)).thenReturn(List.of(inheritedTemplate));

        List<TemplateDescriptorEntity> result = service.getTemplatesForResourceRelation(7);

        assertEquals(List.of(inheritedTemplate), result);
        verify(permissionBoundary).hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ, master, null);
        verify(templateService, never()).getGlobalTemplatesForResourceRelation(relation);
    }
}
