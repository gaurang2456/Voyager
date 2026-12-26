package dev.kishore.voyager.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TripPhotoRequest {

    @NotBlank(message = "Photo URL is required")
    private String url;

    private String title;

    private String locationName;
}
