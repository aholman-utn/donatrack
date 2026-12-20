package com.tp.donatrack.dtos;

import java.util.List;

public record ConfirmarRecepcionRequest(
        List<String> fotosUrls
) {}