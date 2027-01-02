Modello per il riconoscimento della persona, usato durante la compilazione. Non serve scaricarlo: è già dentro l'app.

`persona.onnx` deriva da IS-Net general use (Xuebin Qin e altri, DIS, licenza Apache 2.0), distribuito dal progetto rembg; pesi a 16 bit e misura d'ingresso variabile.

Modelli che FotoLuce scarica solo quando si accende la funzione:

- scene.onnx (Etichette): parte visiva di SigLIP 2 base patch16-224, Google, licenza Apache 2.0, versione ONNX di onnx-community con i pesi portati a 8 bit.
- visi.onnx (Persone): AuraFace v1, fal, licenza Apache 2.0, pesi portati a 8 bit.
- grande.onnx (Recupera foto piccola): Real-ESRGAN x4plus, Xintao Wang, licenza BSD 3-Clause, pesi portati a 16 bit.
