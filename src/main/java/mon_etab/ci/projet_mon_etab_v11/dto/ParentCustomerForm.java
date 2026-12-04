package mon_etab.ci.projet_mon_etab_v11.dto;

import lombok.Getter;
import lombok.Setter;


public class ParentCustomerForm {
    private String last_name;
    private String first_name;
    private String email;
    private String phone;
    private String address;
    private String city;
    private String country;
    private String birth_date;       // yyyy-MM-dd
    private String birth_place;
    private String gender;           // "M" ou "F"
    private String profession;
    private String id_document_type; // "CNI"
    private String id_document_number;
    private String monthly_income;
    private boolean has_investment_portfolio;
    private String notes;
    private Integer bank;

    public String getLast_name() {
        return last_name;
    }

    public void setLast_name(String last_name) {
        this.last_name = last_name;
    }

    public String getFirst_name() {
        return first_name;
    }

    public void setFirst_name(String first_name) {
        this.first_name = first_name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getBirth_date() {
        return birth_date;
    }

    public void setBirth_date(String birth_date) {
        this.birth_date = birth_date;
    }

    public String getBirth_place() {
        return birth_place;
    }

    public void setBirth_place(String birth_place) {
        this.birth_place = birth_place;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getProfession() {
        return profession;
    }

    public void setProfession(String profession) {
        this.profession = profession;
    }

    public String getId_document_type() {
        return id_document_type;
    }

    public void setId_document_type(String id_document_type) {
        this.id_document_type = id_document_type;
    }

    public String getId_document_number() {
        return id_document_number;
    }

    public void setId_document_number(String id_document_number) {
        this.id_document_number = id_document_number;
    }

    public String getMonthly_income() {
        return monthly_income;
    }

    public void setMonthly_income(String monthly_income) {
        this.monthly_income = monthly_income;
    }

    public boolean isHas_investment_portfolio() {
        return has_investment_portfolio;
    }

    public void setHas_investment_portfolio(boolean has_investment_portfolio) {
        this.has_investment_portfolio = has_investment_portfolio;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Integer getBank() {
        return bank;
    }

    public void setBank(Integer bank) {
        this.bank = bank;
    }
}