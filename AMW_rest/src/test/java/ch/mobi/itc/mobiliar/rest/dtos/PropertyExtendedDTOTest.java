package ch.mobi.itc.mobiliar.rest.dtos;

import ch.puzzle.itc.mobiliar.business.property.control.PropertyEditingService;
import ch.puzzle.itc.mobiliar.business.property.entity.ResourceEditProperty;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

class PropertyExtendedDTOTest {

    @Test
    void shouldMaskEncryptedOverwriteValueAndKeepContextDetails() {
        PropertyExtendedDTO dto = createDto(true, "ciphertext");

        assertThat(dto.getOverwriteInfos().get(0).getOrigin(), is("INSTANCE"));
        assertThat(dto.getOverwriteInfos().get(0).getEnv(), is("DEV"));
        assertThat(dto.getOverwriteInfos().get(0).getVal(), is(ResourceEditProperty.UNDECRYPTED));
    }

    @Test
    void shouldKeepUnencryptedOverwriteValue() {
        PropertyExtendedDTO dto = createDto(false, "plainValue");

        assertThat(dto.getOverwriteInfos().get(0).getVal(), is("plainValue"));
    }

    private PropertyExtendedDTO createDto(boolean encrypted, String overwriteValue) {
        ResourceEditProperty property = new ResourceEditProperty(
                "password", null, "storedValue", null, null, null,
                true, true, encrypted, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null,
                "INSTANCE", "INSTANCE", null, null);
        PropertyEditingService service = new PropertyEditingService();
        PropertyEditingService.DifferingProperty overwriteInfo = service.new DifferingProperty(
                ResourceEditProperty.Origin.INSTANCE, "DEV", overwriteValue);

        return new PropertyExtendedDTO(property, "GLOBAL", null, Collections.singletonList(overwriteInfo));
    }
}
