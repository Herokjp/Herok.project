#!/usr/bin/env python3
"""Compile aura.src.py (syntaxe Python, sens ActionScript 2) en actions Flash : ./compiler.py -> src/resources/aura/aura.bin
Aucune image ni aucun code du jeu : seulement ce fichier. Java (module Aura) ajoute l'en-tete SWF et les reglages."""
import ast, os, struct
ICI = os.path.dirname(os.path.abspath(__file__))
OPS = {ast.Add: b'\x47', ast.Sub: b'\x0b', ast.Mult: b'\x0c', ast.Div: b'\x0d', ast.Mod: b'\x3f'}


def act(code, data): return bytes([code]) + struct.pack('<H', len(data)) + data


def push(v):
    if v is None: d = b'\x03'  # undefined
    elif isinstance(v, bool): d = b'\x05' + bytes([v])
    elif isinstance(v, int) and abs(v) < 2 ** 31: d = b'\x07' + struct.pack('<i', v)
    elif isinstance(v, (int, float)): q = struct.pack('<d', v); d = b'\x06' + q[4:] + q[:4]
    else: d = b'\x00' + v.encode() + b'\0'
    return act(0x96, d)


class C:
    def __init__(self, const): self.const = const

    def e(self, n):
        t = type(n)
        if t is ast.Constant: return push(n.value)
        if t is ast.Name:
            if n.id == 'NUL': return act(0x96, b'\x02')
            return push(self.const[n.id]) if n.id in self.const else push(n.id) + b'\x1c'
        if t is ast.Attribute: return self.e(n.value) + push(n.attr) + b'\x4e'
        if t is ast.Subscript: return self.e(n.value) + self.e(n.slice) + b'\x4e'
        if t is ast.BinOp: return self.e(n.left) + self.e(n.right) + OPS[type(n.op)]
        if t is ast.UnaryOp:
            if type(n.op) is ast.Not: return self.e(n.operand) + b'\x12'
            return push(0) + self.e(n.operand) + b'\x0b'
        if t is ast.BoolOp:
            fin = self.e(n.values[-1])
            for v in reversed(n.values[:-1]):
                fin = b'\x17' + fin
                fin = self.e(v) + b'\x4c' + (b'\x12' if type(n.op) is ast.And else b'') + act(0x9d, struct.pack('<h', len(fin))) + fin
            return fin
        if t is ast.Compare:
            a, b, o = self.e(n.left), self.e(n.comparators[0]), type(n.ops[0])
            return {ast.Eq: a + b + b'\x49', ast.NotEq: a + b + b'\x49\x12', ast.Lt: a + b + b'\x48', ast.Gt: a + b + b'\x67',
                    ast.LtE: a + b + b'\x67\x12', ast.GtE: a + b + b'\x48\x12'}[o]
        if t is ast.IfExp:
            a, b = self.e(n.body), self.e(n.orelse)
            b += act(0x99, struct.pack('<h', len(a)))
            return self.e(n.test) + act(0x9d, struct.pack('<h', len(b))) + b + a
        if t is ast.List: return b''.join(self.e(x) for x in reversed(n.elts)) + push(len(n.elts)) + b'\x42'
        if t is ast.Dict: return b''.join(self.e(k) + self.e(v) for k, v in zip(n.keys, n.values)) + push(len(n.keys)) + b'\x43'
        if t is ast.Call:
            f, args = n.func, n.args
            nouveau = type(f) is ast.Name and f.id == 'new'
            if type(f) is ast.Name and f.id == 'typeof': return self.e(args[0]) + b'\x44'
            if type(f) is ast.Name and f.id == 'getTimer': return b'\x34'
            if nouveau: f, args = args[0], args[1:]
            r = b''.join(self.e(x) for x in reversed(args)) + push(len(args))
            if type(f) is ast.Attribute: return r + self.e(f.value) + push(f.attr) + (b'\x53' if nouveau else b'\x52')
            if type(f) is ast.Subscript: return r + self.e(f.value) + self.e(f.slice) + (b'\x53' if nouveau else b'\x52')
            return r + push(f.id) + (b'\x40' if nouveau else b'\x3d')
        raise SyntaxError(ast.dump(n))

    def bloc(self, l, local): return b''.join(self.s(x, local) for x in l)

    def s(self, n, local):
        t = type(n)
        if t is ast.Expr: return b'' if type(n.value) is ast.Constant else self.e(n.value) + b'\x17'
        if t is ast.Assign:
            c = n.targets[0]
            if type(c) is ast.Name: return push(c.id) + self.e(n.value) + b'\x3c'
            return self.e(c.value) + (push(c.attr) if type(c) is ast.Attribute else self.e(c.slice)) + self.e(n.value) + b'\x4f'
        if t is ast.AugAssign: return self.s(ast.Assign([n.target], ast.BinOp(n.target, n.op, n.value)), local)
        if t is ast.Return: return (self.e(n.value) if n.value else push(None)) + b'\x3e'
        if t is ast.If:
            a, b = self.bloc(n.body, local), self.bloc(n.orelse, local)
            if b: a += act(0x99, struct.pack('<h', len(b)))
            return self.e(n.test) + b'\x12' + act(0x9d, struct.pack('<h', len(a))) + a + b
        if t is ast.While:
            c, a = self.e(n.test) + b'\x12', self.bloc(n.body, local)
            c += act(0x9d, struct.pack('<h', len(a) + 5))
            return c + a + act(0x99, struct.pack('<h', -(len(c) + len(a) + 5)))
        if t is ast.FunctionDef:
            corps = self.bloc(n.body, True)
            noms = [x.arg for x in n.args.args]
            f = act(0x9b, b'\0' + struct.pack('<H', len(noms)) + b''.join(x.encode() + b'\0' for x in noms) + struct.pack('<H', len(corps))) + corps
            return push(n.name) + f + b'\x3c'
        if t is ast.Delete: x = n.targets[0]; return self.e(x.value) + push(x.attr) + b'\x3a\x17'
        if t is ast.Pass: return b''
        raise SyntaxError(ast.dump(n))


arbre = ast.parse(open(os.path.join(ICI, 'aura.src.py'), encoding='utf8').read())
const = {}
corps = []
for n in arbre.body:  # NOM_EN_MAJUSCULES = constante
    if type(n) is ast.Assign and type(n.targets[0]) is ast.Name and n.targets[0].id.isupper() and type(n.value) is ast.Constant: const[n.targets[0].id] = n.value.value
    else: corps.append(n)
sortie = os.path.normpath(os.path.join(ICI, '../../src/resources/aura/aura.bin'))
os.makedirs(os.path.dirname(sortie), exist_ok=True)
octets = C(const).bloc(corps, False) + b'\0'
open(sortie, 'wb').write(octets)
print(sortie, len(octets), 'octets')
