package com.dtached.provisioning.impl;

import com.dtached.model.TeamDivision;
import com.dtached.service.TeamDivisionAssignmentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MembershipDivisionProvisionerTest {

    @Mock private TeamDivisionAssignmentService teamDivisionAssignmentService;
    @InjectMocks private MembershipDivisionProvisioner provisioner;

    @Test
    void createDefault_delegatesWithNullFrenchName() {
        TeamDivision stub = TeamDivision.builder().id(42L).name("Elite").build();
        when(teamDivisionAssignmentService.createDivision(eq(7L), eq("Elite"), isNull())).thenReturn(stub);

        TeamDivision result = provisioner.createDefault(7L, "Elite");

        assertThat(result).isSameAs(stub);
        verify(teamDivisionAssignmentService).createDivision(7L, "Elite", null);
    }
}
