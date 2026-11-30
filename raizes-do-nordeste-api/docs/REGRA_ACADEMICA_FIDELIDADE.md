# Regra acadêmica de fidelidade e consentimento

O programa acadêmico credita um ponto por real completo efetivamente pago,
somente após a entrega do pedido. O crédito é registrado uma única vez por
pedido.

Para este programa, é exigido o consentimento `TRATAMENTO_DADOS`. O registro
mais recente desse tipo para o usuário, ordenado por data de criação e ID,
determina o estado vigente. Só há consentimento vigente quando esse registro
está concedido, não foi revogado e possui uma versão de termo registrada.
Uma recusa ou revogação mais recente prevalece sobre concessões anteriores;
uma concessão posterior volta a habilitar os créditos.

A V10 armazena a versão do termo, mas não define uma versão global atual nem
uma tabela de publicação de termos. Portanto, a regra acadêmica considera
vigente a versão do registro mais recente, sem inferir versões que ainda não
foram registradas para o usuário. O histórico é preservado sem sobrescrita.
