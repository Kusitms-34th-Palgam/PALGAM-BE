package com.palgam.application.user;

import com.palgam.api.user.dto.UpdateDepartmentResponse;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserCommandService {

    private final UserRepository userRepository;

    public UserCommandService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public UpdateDepartmentResponse updateDepartment(Long userId, BusinessDivision businessDivision) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        user.changeBusinessDivision(businessDivision);
        return new UpdateDepartmentResponse(user.getBusinessDivision());
    }
}
