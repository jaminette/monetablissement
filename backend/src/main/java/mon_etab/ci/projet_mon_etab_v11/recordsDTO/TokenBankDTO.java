package mon_etab.ci.projet_mon_etab_v11.recordsDTO;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TokenBankDTO(
        String access,
        @JsonProperty("date_joined") String dateJoined
) {
}
