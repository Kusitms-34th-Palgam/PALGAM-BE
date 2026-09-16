package com.palgam.application.category;

import com.palgam.domain.common.BusinessDivision;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CategoryService {

    public List<String> listBusinessDivisions() {
        return Arrays.stream(BusinessDivision.values())
                .map(Enum::name)
                .toList();
    }
}
