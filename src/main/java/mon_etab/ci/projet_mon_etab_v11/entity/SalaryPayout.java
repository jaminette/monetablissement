package mon_etab.ci.projet_mon_etab_v11.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "salary_payout", indexes = {
        @Index(name = "idx_salary_payout_teacher_month", columnList = "teacher_id, month"),
        @Index(name = "idx_salary_payout_teacher_created", columnList = "teacher_id, created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SalaryPayout {

    public enum Status { PENDING, PAID, CANCELED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "teacher_id", nullable = false)
    private Long teacherId;

    // Stocké sous forme "YYYY-MM" pour simplicité
    @Column(name = "month", length = 7, nullable = false)
    private String month;

    @Column(name = "amount", nullable = false)
    private Double amount;

    @Column(name = "currency", length = 8, nullable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 16, nullable = false)
    private Status status;

    @Column(name = "transaction_id", length = 128)
    private String transactionId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;
}
