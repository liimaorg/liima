package ch.mobi.itc.mobiliar.rest.dtos;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class PropertyDescriptorDTOTest {

    @Test
    public void shouldExposePropertyTypeIdAsCommandData() {
        PropertyDescriptorDTO dto = new PropertyDescriptorDTO();
        dto.setPropertyTypeId(7);

        assertEquals(7, dto.asData().getPropertyTypeId());
    }

    @Test
    public void shouldHaveNoPropertyTypeIdForCustomDescriptor() {
        assertNull(new PropertyDescriptorDTO().asData().getPropertyTypeId());
    }
}
