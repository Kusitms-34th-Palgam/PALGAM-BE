package com.palgam.application.trend;

import com.palgam.api.trend.dto.MegaTrendResponse;
import com.palgam.domain.trend.MegaTrendRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MegaTrendService {

    private final MegaTrendRepository megaTrendRepository;

    public MegaTrendService(MegaTrendRepository megaTrendRepository) {
        this.megaTrendRepository = megaTrendRepository;
    }

    @Transactional(readOnly = true)
    public List<MegaTrendResponse> list() {
        return megaTrendRepository.findAllByOrderBySortOrderAsc().stream()
                .map(MegaTrendResponse::from)
                .toList();
    }
}
