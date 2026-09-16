package com.palgam.domain.positioning;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompetitiveCompanyRepository extends JpaRepository<CompetitiveCompany, Long> {

    Optional<CompetitiveCompany> findByCompanyKey(String companyKey);
}
