package ch.mobi.itc.mobiliar.rest.resources;

import ch.mobi.itc.mobiliar.rest.dtos.TemplateDTO;
import ch.mobi.itc.mobiliar.rest.dtos.TemplateMapper;
import ch.puzzle.itc.mobiliar.business.template.boundary.TemplateEditor;
import ch.puzzle.itc.mobiliar.business.template.entity.TemplateDescriptorEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RelationTemplateCreationTest {

    @InjectMocks
    ResourceRelationsByIdRest resourceRelations;

    @InjectMocks
    ResourceTypeRelationsByIdRest resourceTypeRelations;

    @Spy
    TemplateMapper templateMapper;

    @Mock
    TemplateEditor templateEditor;

    @Test
    void shouldIgnoreSubmittedTemplateIdWhenCreatingResourceRelationTemplate() throws Exception {
        TemplateDTO request = new TemplateDTO();
        request.setId(123);

        resourceRelations.addNewRelationTypeTemplate(1, 2, request);

        ArgumentCaptor<TemplateDescriptorEntity> template = ArgumentCaptor.forClass(TemplateDescriptorEntity.class);
        verify(templateEditor).saveTemplateForRelation(template.capture(), eq(2), eq(true));
        assertNull(template.getValue().getId());
    }

    @Test
    void shouldIgnoreSubmittedTemplateIdWhenCreatingResourceTypeRelationTemplate() throws Exception {
        TemplateDTO request = new TemplateDTO();
        request.setId(123);

        resourceTypeRelations.addNewRelationTypeTemplate(1, 2, request);

        ArgumentCaptor<TemplateDescriptorEntity> template = ArgumentCaptor.forClass(TemplateDescriptorEntity.class);
        verify(templateEditor).saveTemplateForRelation(template.capture(), eq(2), eq(false));
        assertNull(template.getValue().getId());
    }
}
