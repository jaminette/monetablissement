package mon_etab.ci.projet_mon_etab_v11.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateAccountResponse {
    @JsonAlias({"success", "ok", "is_success"})
    private Boolean success;

    @JsonAlias({"status", "code", "result"})
    private String status;

    // Selon l'API: account_id, id, data.account_id, etc. (voir Correctif 2 si enveloppe)
    @JsonAlias({"accountId", "account_id", "id"})
    private String accountId;

    // Très fréquent côté public: account_number, number, accountNo
    @JsonAlias({"accountNumber", "account_number", "number", "accountNo"})
    private String accountNumber;

    @JsonAlias({"message", "msg", "detail"})
    private String message;

    // Si la réponse est enveloppée (ex: { data: { account_number: ... } }),
    // on complètera l’extraction côté service (Correctif 2).
}    // Si la réponse est enveloppée (ex: { data: { account_number: ... } }),
    // on complètera l’extraction côté service (Correctif 2).
